package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.mahak.bhidu.dto.AnswerRequest;
import com.mahak.bhidu.dto.QuestionResponse;
import com.mahak.bhidu.dto.StartRequest;
import com.mahak.bhidu.exception.AiException;
import com.mahak.bhidu.exception.InterviewException;
import com.mahak.bhidu.model.Interview;
import com.mahak.bhidu.model.Turn;
import com.mahak.bhidu.repository.InterviewRepository;
import com.mahak.bhidu.repository.TurnRepository;
import com.mahak.bhidu.service.DomainCatalogService.BankQuestion;
import com.mahak.bhidu.service.DomainCatalogService.DomainBank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);
    private static final Duration RATE_WINDOW = Duration.ofHours(1);
    private static final String FALLBACK_NEXT_QUESTION =
            "Can you walk me through a skill or project from your resume and explain one challenge you solved?";
    private static final String FALLBACK_CLOSING_MESSAGE =
            "Thank you for talking with me today! That wraps up our mock interview. I am preparing your detailed report now — all the best!";

    private final InterviewRepository interviewRepository;
    private final TurnRepository turnRepository;
    private final OpenRouterClient openRouterClient;
    private final PromptBuilder promptBuilder;
    private final DomainCatalogService domainCatalogService;
    private final TransactionTemplate transactionTemplate;
    private static final int MAX_TRACKED_IPS = 10_000;
    private final int minQuestions;
    private final int maxQuestions;
    private final int maxInterviewsPerHour;
    private final int maxEdgeInterviewsPerHour;
    private final Map<String, Deque<Instant>> ipBuckets = new ConcurrentHashMap<>();
    private final Map<String, Deque<Instant>> edgeBuckets = new ConcurrentHashMap<>();

    @Autowired
    public InterviewService(
            InterviewRepository interviewRepository,
            TurnRepository turnRepository,
            OpenRouterClient openRouterClient,
            PromptBuilder promptBuilder,
            DomainCatalogService domainCatalogService,
            TransactionTemplate transactionTemplate,
            @Value("${bhidu.interview.min-questions:5}") int minQuestions,
            @Value("${bhidu.interview.max-questions:15}") int maxQuestions,
            @Value("${bhidu.rate-limit.interviews-per-hour:10}") int maxInterviewsPerHour,
            @Value("${bhidu.rate-limit.edge-interviews-per-hour:60}") int maxEdgeInterviewsPerHour) {
        this.interviewRepository = interviewRepository;
        this.turnRepository = turnRepository;
        this.openRouterClient = openRouterClient;
        this.promptBuilder = promptBuilder;
        this.domainCatalogService = domainCatalogService;
        this.transactionTemplate = transactionTemplate;
        this.minQuestions = Math.max(1, minQuestions);
        this.maxQuestions = Math.max(this.minQuestions, maxQuestions);
        this.maxInterviewsPerHour = Math.max(1, maxInterviewsPerHour);
        this.maxEdgeInterviewsPerHour = Math.max(this.maxInterviewsPerHour, maxEdgeInterviewsPerHour);
    }

    public QuestionResponse startInterview(StartRequest request, String clientIp) {
        return startInterview(request, new ClientIpResolver.ResolvedClientIp(clientIp, clientIp, true));
    }

    public QuestionResponse startInterview(StartRequest request, ClientIpResolver.ResolvedClientIp resolvedIp) {
        enforceRateLimit(resolvedIp);

        String resumeText = request.resumeText().trim();
        String experience = normalizeExperience(request.experience());
        String selectedDomain = truncate(request.domain() == null ? "" : request.domain().trim(), 80);
        if (selectedDomain.isEmpty()) {
            selectedDomain = domainCatalogService.detectDomainName(resumeText);
        }
        Optional<DomainBank> bankOpt = domainCatalogService.findBank(selectedDomain);
        String focusTopic = "";
        if (bankOpt.isPresent()) {
            selectedDomain = bankOpt.get().name();
            focusTopic = domainCatalogService.resolveTopicName(bankOpt.get(), request.focusTopic());
        }
        String clientId = normalizeClientId(request.clientId());
        String interviewRound = normalizeInterviewRound(request.interviewRound());
        String firstRound = initialRoundLabel(interviewRound);
        String firstTopic = "Introduction".equals(firstRound) ? "Introduction" : firstRound;
        String firstQuestionId = null;
        String firstDifficulty = null;

        String domain = selectedDomain;
        String firstQuestion = "";

        // Keep OpenRouter requests low: build Q1 locally when the JSON bank already covers the domain/round.
        if (interviewRound != null && ("behavioural".equals(interviewRound) || "hr".equals(interviewRound))) {
            String label = "hr".equals(interviewRound) ? "HR" : "Behavioural";
            Set<String> histIds = new HashSet<>();
            Set<String> histTexts = new HashSet<>();
            if (clientId != null && !domain.isEmpty()) {
                for (Turn h : turnRepository.findHistoryByClientIdAndDomain(clientId, domain)) {
                    if (h.getQuestionId() != null) histIds.add(h.getQuestionId());
                    histTexts.add(normalizeQuestion(h.getQuestion()));
                }
            }
            Optional<BankQuestion> sharedFirst = domainCatalogService.pickSharedRoundQuestion(label, histIds, histTexts, Set.of(), Set.of());
            if (sharedFirst.isPresent()) {
                BankQuestion q = sharedFirst.get();
                firstQuestion = "Hi, I am Bhidu. Let's start the " + label + " round. " + q.text();
                firstTopic = q.topic();
                firstQuestionId = q.id();
                firstDifficulty = q.difficulty();
            }
        } else if (bankOpt.isPresent() && ("full".equals(interviewRound))) {
            domain = bankOpt.get().name();
            String topicNote = focusTopic.isEmpty() ? "" : " focusing on " + focusTopic;
            firstQuestion = "Hi, I am Bhidu. Today's interview is on " + domain + topicNote + ". Could you please introduce yourself?";
        } else if (bankOpt.isPresent() && "technical".equals(interviewRound)) {
            domain = bankOpt.get().name();
            Set<String> histIds = new HashSet<>();
            Set<String> histTexts = new HashSet<>();
            if (clientId != null) {
                for (Turn h : turnRepository.findHistoryByClientIdAndDomain(clientId, domain)) {
                    if (h.getQuestionId() != null) histIds.add(h.getQuestionId());
                    histTexts.add(normalizeQuestion(h.getQuestion()));
                }
            }
            Optional<BankQuestion> techFirst = domainCatalogService.pickNextQuestion(
                    bankOpt.get(), focusTopic, DomainCatalogService.difficultyOrderForTechnicalProgression(0), histIds, histTexts, Set.of(), Set.of());
            if (techFirst.isPresent()) {
                BankQuestion q = techFirst.get();
                firstQuestion = "Hi, I am Bhidu. Let's start the Technical round for " + domain + ". " + q.text();
                firstTopic = q.topic();
                firstQuestionId = q.id();
                firstDifficulty = q.difficulty();
            }
        }

        if (firstQuestion.isEmpty()) {
            // Call OpenRouter outside the DB transaction so no JDBC connection sits idle waiting on HTTP.
            JsonNode startJson = openRouterClient.generateJson(
                    promptBuilder.buildStartSystemPrompt(experience, resumeText, selectedDomain, focusTopic, interviewRound),
                    promptBuilder.buildStartMessages(),
                    PromptBuilder.START_RESPONSE_SCHEMA);

            if (domain.isEmpty()) {
                domain = truncate(startJson.path("domain").asText("").trim(), 80);
            }
            if (domain.isEmpty()) {
                domain = "General Software";
            }
            firstQuestion = truncate(startJson.path("question").asText("").trim(), 2000);
            if (firstQuestion.isEmpty()) {
                throw new AiException(502, "EMPTY_RESPONSE", "OpenRouter did not return an opening question. Please try again.");
            }
        } else if (domain.isEmpty()) {
            domain = "General Software";
        }

        final String finalDomain = domain;
        final String finalFocusTopic = focusTopic.isEmpty() ? null : focusTopic;
        final String finalInterviewRound = interviewRound;
        final String finalFirstQuestion = firstQuestion;
        final String finalFirstTopic = firstTopic;
        final String finalFirstQuestionId = firstQuestionId;
        final String finalFirstDifficulty = firstDifficulty;
        Interview saved = transactionTemplate.execute(status -> {
            Interview interview = interviewRepository.save(
                    new Interview(resumeText, experience, finalDomain, clientId, finalFocusTopic, finalInterviewRound, Interview.STATUS_IN_PROGRESS));
            turnRepository.save(new Turn(interview, 1, finalFirstQuestion, finalFirstTopic, finalFirstQuestionId, finalFirstDifficulty, firstRound, false));
            return interview;
        });

        return QuestionResponse.started(saved.getId(), finalFirstQuestion, finalDomain, finalFocusTopic, finalFirstTopic, firstRound, finalInterviewRound, finalFirstDifficulty);
    }

    public QuestionResponse submitAnswer(Long interviewId, AnswerRequest request) {
        String answerText = request.answer().trim();

        InterviewSnapshot snapshot = transactionTemplate.execute(status -> {
            Interview interview = interviewRepository.findById(interviewId)
                    .orElseThrow(() -> new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found."));
            if (!Interview.STATUS_IN_PROGRESS.equals(interview.getStatus())) {
                throw new InterviewException(409, "INTERVIEW_ENDED", "This interview has already ended.");
            }
            List<Turn> turns = turnRepository.findByInterviewIdOrderBySeqAsc(interviewId);
            if (turns.isEmpty()) {
                throw new InterviewException(409, "NO_ACTIVE_QUESTION", "No active question found for this interview.");
            }
            Turn currentTurn = turns.get(turns.size() - 1);
            if (currentTurn.getAnswer() != null) {
                throw new InterviewException(409, "ALREADY_ANSWERED", "The latest question has already been answered.");
            }
            String domain = (interview.getDomain() == null || interview.getDomain().isBlank())
                    ? "General Software"
                    : interview.getDomain();
            List<Turn> historyTurns = (interview.getClientId() != null && !interview.getClientId().isBlank())
                    ? turnRepository.findHistoryByClientIdAndDomain(interview.getClientId(), domain).stream()
                            .filter(t -> !interviewId.equals(t.getInterview().getId()))
                            .toList()
                    : List.of();
            return new InterviewSnapshot(
                    interview.getResumeText(),
                    interview.getExperience(),
                    domain,
                    interview.getFocusTopic(),
                    interview.getInterviewRound(),
                    turns,
                    historyTurns,
                    currentTurn);
        });

        int answeredCount = snapshot.currentTurn().getSeq();
        int nextQuestionNumber = answeredCount + 1;
        Optional<DomainBank> bankOpt = domainCatalogService.findBank(snapshot.domain());
        String focusTopic = snapshot.focusTopic() == null ? "" : snapshot.focusTopic();
        String mode = normalizeInterviewRound(snapshot.interviewRound());
        boolean continuousMode = mode != null;

        Set<String> historyIds = new HashSet<>();
        Set<String> historyTexts = new HashSet<>();
        for (Turn h : snapshot.historyTurns()) {
            if (h.getQuestionId() != null && !h.getQuestionId().isBlank()) {
                historyIds.add(h.getQuestionId());
            }
            historyTexts.add(normalizeQuestion(h.getQuestion()));
        }
        Set<String> currentTexts = new HashSet<>();
        Set<String> currentTopics = new HashSet<>();
        int mainQuestionsAsked = 0;
        int technicalMainAsked = 0;
        for (Turn t : snapshot.turns()) {
            currentTexts.add(normalizeQuestion(t.getQuestion()));
            if (t.getTopic() != null && !t.getTopic().isBlank()) {
                currentTopics.add(t.getTopic().toLowerCase(Locale.ROOT));
            }
            if (!t.isFollowUp()) {
                mainQuestionsAsked++;
                if ("Technical".equalsIgnoreCase(t.getRound())) {
                    technicalMainAsked++;
                }
            }
        }

        String currentRoundLabel = snapshot.currentTurn().getRound() == null || snapshot.currentTurn().getRound().isBlank()
                ? "Technical"
                : snapshot.currentTurn().getRound();
        String nextRoundLabel;
        List<String> difficultyOrder;
        if (continuousMode) {
            switch (mode) {
                case "technical" -> {
                    nextRoundLabel = "Technical";
                    difficultyOrder = DomainCatalogService.difficultyOrderForTechnicalProgression(technicalMainAsked);
                }
                case "project" -> {
                    nextRoundLabel = "Project";
                    difficultyOrder = DomainCatalogService.difficultyOrderForExperience(snapshot.experience());
                }
                case "behavioural" -> {
                    nextRoundLabel = "Behavioural";
                    difficultyOrder = List.of("easy", "medium", "hard");
                }
                case "hr" -> {
                    nextRoundLabel = "HR";
                    difficultyOrder = List.of("easy", "medium", "hard");
                }
                default -> {
                    // Full interview: Q1 Introduction, then rotate 2 Project, 4 Technical, 1 Behavioural, 1 HR (harder each cycle).
                    int mainIndex = Math.max(0, mainQuestionsAsked - 1);
                    int cycleIndex = mainIndex / 8;
                    nextRoundLabel = DomainCatalogService.fullInterviewRoundAt(mainIndex);
                    difficultyOrder = DomainCatalogService.difficultyOrderForCycle(snapshot.experience(), cycleIndex);
                }
            }
        } else {
            nextRoundLabel = (bankOpt.isPresent() && focusTopic.isBlank() && DomainCatalogService.isProjectSlot(nextQuestionNumber))
                    ? "Project"
                    : "Technical";
            difficultyOrder = DomainCatalogService.difficultyOrderForExperience(snapshot.experience());
        }

        boolean projectSlot = "Project".equalsIgnoreCase(nextRoundLabel);
        boolean sharedRoundSlot = "Behavioural".equalsIgnoreCase(nextRoundLabel) || "HR".equalsIgnoreCase(nextRoundLabel);
        boolean canFollowUp = continuousMode
                && !snapshot.currentTurn().isFollowUp()
                && !"Introduction".equalsIgnoreCase(currentRoundLabel)
                && !isBlankOrNoAnswer(answerText);

        Optional<BankQuestion> plannedBankOpt = Optional.empty();
        if (sharedRoundSlot) {
            plannedBankOpt = domainCatalogService.pickSharedRoundQuestion(
                    nextRoundLabel, historyIds, historyTexts, currentTexts, currentTopics);
        } else if (bankOpt.isPresent()) {
            plannedBankOpt = domainCatalogService.pickNextQuestion(
                    bankOpt.get(),
                    "Technical".equalsIgnoreCase(nextRoundLabel) ? focusTopic : "",
                    difficultyOrder,
                    historyIds,
                    historyTexts,
                    currentTexts,
                    currentTopics);
        }

        String systemPrompt = promptBuilder.buildTurnSystemPrompt(
                snapshot.experience(),
                snapshot.domain(),
                snapshot.resumeText(),
                snapshot.turns(),
                answeredCount,
                minQuestions,
                maxQuestions,
                nextRoundLabel)
                + PromptBuilder.roundScoringRubric(currentRoundLabel, canFollowUp, nextRoundLabel);
        List<OpenRouterClient.Message> messages = promptBuilder.buildTurnMessages(snapshot.turns(), answerText);

        Integer score = null;
        String reaction = "okay";
        String feedback = "";
        String gap = "";
        String modelNextQuestion = "";
        boolean needsFollowUp = false;
        String followUpQuestion = "";
        String closingMessage = "";
        boolean modelDone = false;
        boolean evaluationSucceeded = false;
        String notice = null;

        // Single OpenRouter call evaluates the latest answer (and generates follow-up / project questions as needed).
        try {
            JsonNode eval = openRouterClient.generateJson(systemPrompt, messages, PromptBuilder.TURN_RESPONSE_SCHEMA);
            score = clamp(eval.path("score").asInt(0), 0, 10);
            reaction = reactionForScore(score);
            feedback = truncate(eval.path("feedback").asText("").trim(), 2000);
            gap = truncate(eval.path("gap").asText("").trim(), 2000);
            modelNextQuestion = truncate(eval.path("nextQuestion").asText("").trim(), 2000);
            needsFollowUp = eval.path("needsFollowUp").asBoolean(false);
            followUpQuestion = truncate(eval.path("followUpQuestion").asText("").trim(), 2000);
            closingMessage = truncate(eval.path("closingMessage").asText("").trim(), 1000);
            modelDone = eval.path("done").asBoolean(false);
            evaluationSucceeded = true;
        } catch (AiException ex) {
            // Never lose saved answers: record the answer unscored and continue with JSON bank / fallback question.
            log.warn("AI unavailable during answer evaluation/generation ({}); saving answer unscored and continuing.", ex.getCode());
            notice = "Your answer was saved. AI scoring is temporarily unavailable (" + ex.getMessage() + ") — continuing with the next question; you can generate your report later.";
        }

        boolean done = false;
        String nextQuestion = "";
        String nextTopic = null;
        String nextQuestionId = null;
        String nextDifficulty = null;
        String finalNextRound = nextRoundLabel;
        boolean finalFollowUp = false;

        // Follow-up check: at most one follow-up per main question when an answer is vague.
        if (canFollowUp && needsFollowUp && !followUpQuestion.isEmpty() && !isDuplicateQuestion(followUpQuestion, snapshot.turns())) {
            nextQuestion = followUpQuestion;
            nextTopic = snapshot.currentTurn().getTopic();
            nextQuestionId = null;
            nextDifficulty = snapshot.currentTurn().getDifficulty();
            finalNextRound = currentRoundLabel;
            finalFollowUp = true;
        } else if (!continuousMode && answeredCount >= maxQuestions) {
            done = true;
        } else if (!continuousMode && answeredCount >= minQuestions && modelDone) {
            done = true;
        } else if (sharedRoundSlot && plannedBankOpt.isPresent()) {
            BankQuestion sharedQ = plannedBankOpt.get();
            nextQuestion = sharedQ.text();
            nextTopic = sharedQ.topic();
            nextQuestionId = sharedQ.id();
            nextDifficulty = sharedQ.difficulty();
        } else if (projectSlot) {
            boolean usableProjectQ = !modelNextQuestion.isEmpty()
                    && !isDuplicateQuestion(modelNextQuestion, snapshot.turns())
                    && !historyTexts.contains(normalizeQuestion(modelNextQuestion))
                    && isValidProjectQuestion(modelNextQuestion, snapshot.resumeText(), bankOpt, promptBuilder);
            if (usableProjectQ) {
                nextQuestion = modelNextQuestion;
                nextTopic = "Projects";
                nextQuestionId = null;
                nextDifficulty = difficultyOrder.get(0);
            } else if (plannedBankOpt.isPresent()) {
                BankQuestion bankQ = plannedBankOpt.get();
                nextQuestion = bankQ.text();
                nextTopic = bankQ.topic();
                nextQuestionId = bankQ.id();
                nextDifficulty = bankQ.difficulty();
                finalNextRound = "Technical";
            } else {
                nextQuestion = pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
                nextTopic = "Technical";
                nextDifficulty = difficultyOrder.get(0);
                finalNextRound = "Technical";
            }
        } else if (bankOpt.isPresent() && plannedBankOpt.isPresent()) {
            BankQuestion bankQ = plannedBankOpt.get();
            nextQuestion = bankQ.text();
            nextTopic = bankQ.topic();
            nextQuestionId = bankQ.id();
            nextDifficulty = bankQ.difficulty();
        } else if (!continuousMode && answeredCount < minQuestions) {
            nextQuestion = modelNextQuestion;
            if (nextQuestion.isEmpty() || isDuplicateQuestion(nextQuestion, snapshot.turns())) {
                if (evaluationSucceeded) {
                    String retryPrompt = systemPrompt + "\nIMPORTANT: Your previous draft repeated an already-asked question or was blank. Return a completely DIFFERENT, new short question for " + snapshot.domain() + ".";
                    try {
                        JsonNode retryEval = openRouterClient.generateJson(retryPrompt, messages, PromptBuilder.TURN_RESPONSE_SCHEMA);
                        String retryQ = truncate(retryEval.path("nextQuestion").asText("").trim(), 2000);
                        if (!retryQ.isEmpty() && !isDuplicateQuestion(retryQ, snapshot.turns())) {
                            nextQuestion = retryQ;
                        } else {
                            nextQuestion = pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
                        }
                    } catch (AiException ex) {
                        nextQuestion = pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
                    }
                } else {
                    nextQuestion = pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
                }
            }
        } else if (continuousMode) {
            nextQuestion = (!modelNextQuestion.isEmpty() && !isDuplicateQuestion(modelNextQuestion, snapshot.turns()))
                    ? modelNextQuestion
                    : pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
            nextTopic = nextRoundLabel;
        } else {
            done = modelDone || modelNextQuestion.isEmpty() || isDuplicateQuestion(modelNextQuestion, snapshot.turns());
            nextQuestion = modelNextQuestion;
        }

        final boolean finalDone = done;
        final boolean finalEvaluated = evaluationSucceeded;
        final Integer finalScore = score;
        final String finalFeedback = feedback;
        final String finalGap = gap;
        final String finalNextQuestion = nextQuestion;
        final String finalNextTopic = nextTopic;
        final String finalNextQuestionId = nextQuestionId;
        final String finalNextDifficulty = nextDifficulty;
        final String persistedNextRound = finalNextRound;
        final boolean persistedFollowUp = finalFollowUp;

        transactionTemplate.executeWithoutResult(status -> {
            Interview interview = interviewRepository.findById(interviewId)
                    .orElseThrow(() -> new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found."));
            if (!Interview.STATUS_IN_PROGRESS.equals(interview.getStatus())) {
                throw new InterviewException(409, "INTERVIEW_ENDED", "This interview has already ended.");
            }
            Turn currentTurn = turnRepository.findTopByInterviewIdOrderBySeqDesc(interviewId)
                    .orElseThrow(() -> new InterviewException(409, "NO_ACTIVE_QUESTION", "No active question found."));
            if (currentTurn.getSeq() != answeredCount || currentTurn.getAnswer() != null) {
                throw new InterviewException(409, "ALREADY_ANSWERED", "This question has already been answered.");
            }

            if (finalEvaluated && finalScore != null) {
                currentTurn.recordEvaluation(truncate(answerText, 10000), finalScore, finalFeedback, finalGap);
            } else {
                currentTurn.recordUnscoredAnswer(truncate(answerText, 10000));
            }
            turnRepository.save(currentTurn);

            if (finalDone) {
                interview.setStatus(Interview.STATUS_READY_FOR_REPORT);
                interviewRepository.save(interview);
            } else {
                turnRepository.save(new Turn(interview, answeredCount + 1, finalNextQuestion, finalNextTopic, finalNextQuestionId, finalNextDifficulty, persistedNextRound, persistedFollowUp));
            }
        });

        // Return avatar reaction, verdict (good|partial|weak), and short spoken feedback (numeric score and gap stay hidden until the final report).
        String verdict = verdictForAnswer(answerText, finalScore, evaluationSucceeded);
        String spokenFeedback = evaluationSucceeded ? truncate(finalFeedback, 500) : "";
        if (finalDone) {
            String closing = closingMessage.isEmpty() ? FALLBACK_CLOSING_MESSAGE : closingMessage;
            return QuestionResponse.finished(reaction, closing, verdict, spokenFeedback);
        }
        return QuestionResponse.next(finalNextQuestion, reaction, finalNextTopic, persistedNextRound, persistedFollowUp, notice, finalNextDifficulty, verdict, spokenFeedback);
    }

    private void enforceRateLimit(ClientIpResolver.ResolvedClientIp resolvedIp) {
        String visitorKey = normalizeBucketKey(resolvedIp.visitorIp());
        String edgeKey = normalizeBucketKey(resolvedIp.edgeIp());
        Instant now = Instant.now();
        Instant cutoff = now.minus(RATE_WINDOW);

        // When behind an unverified proxy header (e.g. vercel-render without a shared secret),
        // also enforce a ceiling on the unspoofable edge IP so fake headers cannot bypass limits.
        boolean checkEdgeBucket = !resolvedIp.verifiedProxy() && !edgeKey.equals(visitorKey);
        if (checkEdgeBucket) {
            checkAndPeekBucket(edgeBuckets, edgeKey, maxEdgeInterviewsPerHour, cutoff);
        }
        checkAndRecordBucket(ipBuckets, visitorKey, maxInterviewsPerHour, now, cutoff);
        if (checkEdgeBucket) {
            recordBucket(edgeBuckets, edgeKey, now, cutoff);
        }
    }

    private void checkAndPeekBucket(Map<String, Deque<Instant>> map, String key, int limit, Instant cutoff) {
        Deque<Instant> bucket = map.get(key);
        if (bucket == null) {
            return;
        }
        synchronized (bucket) {
            evictExpired(bucket, cutoff);
            if (bucket.size() >= limit) {
                throw new InterviewException(
                        429,
                        "INTERVIEW_RATE_LIMITED",
                        "Too many interviews started from this network recently. Please try again later.");
            }
        }
    }

    private void checkAndRecordBucket(Map<String, Deque<Instant>> map, String key, int limit, Instant now, Instant cutoff) {
        pruneMapIfNeeded(map, cutoff);
        Deque<Instant> bucket = map.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (bucket) {
            evictExpired(bucket, cutoff);
            if (bucket.size() >= limit) {
                throw new InterviewException(
                        429,
                        "INTERVIEW_RATE_LIMITED",
                        "Too many interviews started from your IP recently. Please try again later.");
            }
            bucket.addLast(now);
        }
    }

    private void recordBucket(Map<String, Deque<Instant>> map, String key, Instant now, Instant cutoff) {
        pruneMapIfNeeded(map, cutoff);
        Deque<Instant> bucket = map.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (bucket) {
            evictExpired(bucket, cutoff);
            bucket.addLast(now);
        }
    }

    private static void evictExpired(Deque<Instant> bucket, Instant cutoff) {
        while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) {
            bucket.pollFirst();
        }
    }

    private static void pruneMapIfNeeded(Map<String, Deque<Instant>> map, Instant cutoff) {
        if (map.size() < MAX_TRACKED_IPS) {
            return;
        }
        map.entrySet().removeIf(entry -> {
            Deque<Instant> bucket = entry.getValue();
            synchronized (bucket) {
                evictExpired(bucket, cutoff);
                return bucket.isEmpty();
            }
        });
    }

    void clearRateLimits() {
        ipBuckets.clear();
        edgeBuckets.clear();
    }

    private static String normalizeBucketKey(String ip) {
        return (ip == null || ip.isBlank()) ? "unknown" : ip.trim();
    }

    static String normalizeExperience(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.equals("0") || lower.equals("0 year") || lower.equals("0 years") || lower.equals("fresher")) {
            return "Fresher";
        }
        if (trimmed.equals("1")) {
            return "1 year";
        }
        if (trimmed.matches("\\d{1,2}")) {
            return trimmed + " years";
        }
        return trimmed;
    }

    static boolean isDuplicateQuestion(String candidate, List<Turn> previousTurns) {
        String normalizedCandidate = normalizeQuestion(candidate);
        if (normalizedCandidate.isEmpty()) {
            return true;
        }
        for (Turn turn : previousTurns) {
            if (normalizedCandidate.equals(normalizeQuestion(turn.getQuestion()))) {
                return true;
            }
        }
        return false;
    }

    private static String pickNonDuplicateFallback(String domain, List<Turn> previousTurns) {
        List<String> candidates = List.of(
                FALLBACK_NEXT_QUESTION,
                "Which skill or certification on your resume are you most confident in for " + domain + ", and how have you applied it?",
                "Tell me about a tough deadline or problem you worked through on one of your projects or roles, and what you learned.");
        for (String q : candidates) {
            if (!isDuplicateQuestion(q, previousTurns)) {
                return q;
            }
        }
        return FALLBACK_NEXT_QUESTION;
    }

    private static final Set<String> PROJECT_STOP_WORDS = Set.of(
            "about", "after", "again", "built", "using", "based", "build", "create", "created", "developed",
            "worked", "system", "service", "application", "project", "projects", "backend", "frontend",
            "spring", "boot", "java", "python", "react", "javascript", "typescript", "mysql", "postgres",
            "postgresql", "mongodb", "docker", "kafka", "redis", "html", "tailwind", "django", "flask",
            "fastapi", "pandas", "numpy", "pytorch", "tensorflow", "scikit", "learn", "sql", "rest",
            "apis", "http", "json", "junit", "mockito", "hibernate", "data", "with", "from", "that",
            "this", "your", "have", "into", "over", "under", "when", "what", "which", "where", "were",
            "been", "their", "them", "they", "would", "could", "should", "also", "like", "more", "most",
            "such", "other", "than", "then", "used", "implemented", "managed", "features", "feature",
            "user", "users", "role", "search", "code", "design", "logic", "test", "tests", "unit", "validation",
            "difference", "between", "explain", "compare", "does", "work", "internally"
    );

    static boolean isValidProjectQuestion(
            String question,
            String resumeText,
            Optional<DomainBank> bankOpt,
            PromptBuilder promptBuilder) {
        String normQ = normalizeQuestion(question);
        if (normQ.isEmpty()) {
            return false;
        }
        Set<String> qTokens = meaningfulTokens(normQ);

        String projectsSection = promptBuilder.extractSections(resumeText).getOrDefault("Projects", "");
        Set<String> projectTokens = meaningfulTokens(normalizeQuestion(projectsSection));
        boolean mentionsResumeProject = false;
        for (String pTok : projectTokens) {
            if (pTok.length() >= 4 && qTokens.contains(pTok)) {
                mentionsResumeProject = true;
                break;
            }
        }

        if (!mentionsResumeProject && bankOpt.isPresent()) {
            for (DomainCatalogService.TopicBank topic : bankOpt.get().topics()) {
                for (BankQuestion bq : topic.questions()) {
                    String normBank = normalizeQuestion(bq.text());
                    if (normQ.equals(normBank)) {
                        return false;
                    }
                    Set<String> bTokens = meaningfulTokens(normBank);
                    if (bTokens.size() >= 2 && overlapRatio(qTokens, bTokens) >= 0.6) {
                        return false;
                    }
                }
            }
        }

        if (mentionsResumeProject) {
            return true;
        }

        boolean genericTextbook = normQ.contains("difference between") || normQ.contains("vs ") || normQ.contains("versus ");
        if (genericTextbook) {
            return false;
        }
        String lower = question.toLowerCase(Locale.ROOT);
        return lower.matches(".*\\b(your|this|that|the)\\s+(?:[a-z0-9-]+\\s+){0,2}(project|app|application|website|api|dashboard|service|system|pipeline|model|portal|capstone)\\b.*")
                || lower.matches(".*\\byou\\s+(built|created|developed|implemented|designed|deployed|worked\\s+on)\\b.*");
    }

    private static Set<String> meaningfulTokens(String normalizedText) {
        Set<String> tokens = new HashSet<>();
        if (normalizedText == null || normalizedText.isBlank()) {
            return tokens;
        }
        for (String token : normalizedText.split(" ")) {
            if (token.length() >= 4 && !PROJECT_STOP_WORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }

    private static double overlapRatio(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        int shared = 0;
        for (String t : a) {
            if (b.contains(t)) {
                shared++;
            }
        }
        int denom = Math.min(a.size(), b.size());
        return denom == 0 ? 0.0 : (double) shared / denom;
    }

    private static String normalizeQuestion(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    static String reactionForScore(int score) {
        if (score >= 8) {
            return "great";
        }
        if (score >= 5) {
            return "okay";
        }
        return "think";
    }

    static String verdictForAnswer(String answerText, Integer score, boolean evaluationSucceeded) {
        if (isUnsureOrNoAnswer(answerText)) {
            return "weak";
        }
        if (!evaluationSucceeded || score == null) {
            return "partial";
        }
        if (score >= 8) {
            return "good";
        }
        if (score >= 5) {
            return "partial";
        }
        return "weak";
    }

    private static boolean isUnsureOrNoAnswer(String text) {
        if (isBlankOrNoAnswer(text)) {
            return true;
        }
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9'\\s]", " ").replaceAll("\\s+", " ").trim();
        int words = normalized.isEmpty() ? 0 : normalized.split(" ").length;
        return words <= 8 && normalized.matches(".*\\b(i\\s+)?(don'?t|do\\s+not)\\s+know\\b.*|.*\\bno\\s+idea\\b.*|.*\\bnot\\s+sure\\b.*|\\b(skip|pass)\\b");
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    static String normalizeInterviewRound(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "full", "full interview" -> "full";
            case "technical", "technical only" -> "technical";
            case "project", "project only", "projects" -> "project";
            case "behavioural", "behavioral", "behavioural only", "behavioral only" -> "behavioural";
            case "hr", "hr only" -> "hr";
            default -> "full";
        };
    }

    private static String initialRoundLabel(String mode) {
        if (mode == null) {
            return "Introduction";
        }
        return switch (mode) {
            case "technical" -> "Technical";
            case "project" -> "Project";
            case "behavioural" -> "Behavioural";
            case "hr" -> "HR";
            default -> "Introduction";
        };
    }

    private static boolean isBlankOrNoAnswer(String text) {
        if (text == null) {
            return true;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() || "(no answer)".equalsIgnoreCase(trimmed);
    }

    private static String normalizeClientId(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : truncate(trimmed, 64);
    }

    private record InterviewSnapshot(
            String resumeText,
            String experience,
            String domain,
            String focusTopic,
            String interviewRound,
            List<Turn> turns,
            List<Turn> historyTurns,
            Turn currentTurn) {
    }
}
