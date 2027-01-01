package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.mahak.bhidu.dto.AnswerRequest;
import com.mahak.bhidu.dto.QuestionResponse;
import com.mahak.bhidu.dto.StartRequest;
import com.mahak.bhidu.exception.GeminiException;
import com.mahak.bhidu.exception.InterviewException;
import com.mahak.bhidu.model.Interview;
import com.mahak.bhidu.model.Turn;
import com.mahak.bhidu.repository.InterviewRepository;
import com.mahak.bhidu.repository.TurnRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InterviewService {

    private static final Duration RATE_WINDOW = Duration.ofHours(1);
    private static final String FALLBACK_NEXT_QUESTION =
            "Can you walk me through a skill or project from your resume and explain one challenge you solved?";
    private static final String FALLBACK_CLOSING_MESSAGE =
            "Thank you for talking with me today! That wraps up our mock interview. I am preparing your detailed report now — all the best!";

    private final InterviewRepository interviewRepository;
    private final TurnRepository turnRepository;
    private final GeminiClient geminiClient;
    private final PromptBuilder promptBuilder;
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
            GeminiClient geminiClient,
            PromptBuilder promptBuilder,
            TransactionTemplate transactionTemplate,
            @Value("${bhidu.interview.min-questions:5}") int minQuestions,
            @Value("${bhidu.interview.max-questions:15}") int maxQuestions,
            @Value("${bhidu.rate-limit.interviews-per-hour:10}") int maxInterviewsPerHour,
            @Value("${bhidu.rate-limit.edge-interviews-per-hour:60}") int maxEdgeInterviewsPerHour) {
        this.interviewRepository = interviewRepository;
        this.turnRepository = turnRepository;
        this.geminiClient = geminiClient;
        this.promptBuilder = promptBuilder;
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

        // Call Gemini outside the DB transaction so no JDBC connection sits idle waiting on HTTP.
        JsonNode startJson = geminiClient.generateJson(
                promptBuilder.buildStartSystemPrompt(experience, resumeText, selectedDomain),
                promptBuilder.buildStartMessages(),
                PromptBuilder.START_RESPONSE_SCHEMA);

        String domain = !selectedDomain.isEmpty()
                ? selectedDomain
                : truncate(startJson.path("domain").asText("").trim(), 80);
        if (domain.isEmpty()) {
            domain = "General Software";
        }
        String firstQuestion = truncate(startJson.path("question").asText("").trim(), 2000);
        if (firstQuestion.isEmpty()) {
            throw new GeminiException(502, "EMPTY_RESPONSE", "Gemini did not return an opening question. Please try again.");
        }

        final String finalDomain = domain;
        Interview saved = transactionTemplate.execute(status -> {
            Interview interview = interviewRepository.save(
                    new Interview(resumeText, experience, finalDomain, Interview.STATUS_IN_PROGRESS));
            turnRepository.save(new Turn(interview, 1, firstQuestion));
            return interview;
        });

        return QuestionResponse.started(saved.getId(), firstQuestion, finalDomain);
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
            return new InterviewSnapshot(interview.getResumeText(), interview.getExperience(), domain, turns, currentTurn);
        });

        int answeredCount = snapshot.currentTurn().getSeq();
        String systemPrompt = promptBuilder.buildTurnSystemPrompt(
                snapshot.experience(),
                snapshot.domain(),
                snapshot.resumeText(),
                snapshot.turns(),
                answeredCount,
                minQuestions,
                maxQuestions);
        List<GeminiClient.Message> messages = promptBuilder.buildTurnMessages(snapshot.turns(), answerText);

        // Single Gemini call returns BOTH hidden evaluation and next question.
        JsonNode eval = geminiClient.generateJson(systemPrompt, messages, PromptBuilder.TURN_RESPONSE_SCHEMA);

        int score = clamp(eval.path("score").asInt(0), 0, 10);
        String reaction = reactionForScore(score);
        String feedback = truncate(eval.path("feedback").asText("").trim(), 2000);
        String gap = truncate(eval.path("gap").asText("").trim(), 2000);
        String nextQuestion = truncate(eval.path("nextQuestion").asText("").trim(), 2000);
        String closingMessage = truncate(eval.path("closingMessage").asText("").trim(), 1000);
        boolean modelDone = eval.path("done").asBoolean(false);

        boolean done;
        if (answeredCount >= maxQuestions) {
            done = true;
        } else if (answeredCount < minQuestions) {
            done = false;
            if (nextQuestion.isEmpty() || isDuplicateQuestion(nextQuestion, snapshot.turns())) {
                String retryPrompt = systemPrompt + "\nIMPORTANT: Your previous draft repeated an already-asked question or was blank. Return a completely DIFFERENT, new short question for " + snapshot.domain() + ".";
                JsonNode retryEval = geminiClient.generateJson(retryPrompt, messages, PromptBuilder.TURN_RESPONSE_SCHEMA);
                String retryQ = truncate(retryEval.path("nextQuestion").asText("").trim(), 2000);
                if (!retryQ.isEmpty() && !isDuplicateQuestion(retryQ, snapshot.turns())) {
                    nextQuestion = retryQ;
                } else {
                    nextQuestion = pickNonDuplicateFallback(snapshot.domain(), snapshot.turns());
                }
            }
        } else {
            done = modelDone || nextQuestion.isEmpty() || isDuplicateQuestion(nextQuestion, snapshot.turns());
        }

        final boolean finalDone = done;
        final String finalNextQuestion = nextQuestion;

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

            currentTurn.recordEvaluation(truncate(answerText, 10000), score, feedback, gap);
            turnRepository.save(currentTurn);

            if (finalDone) {
                interview.setStatus(Interview.STATUS_READY_FOR_REPORT);
                interviewRepository.save(interview);
            } else {
                turnRepository.save(new Turn(interview, answeredCount + 1, finalNextQuestion));
            }
        });

        // Return only the avatar reaction (plus closing line when done); score, feedback, and gap stay hidden until the final report.
        if (finalDone) {
            String closing = closingMessage.isEmpty() ? FALLBACK_CLOSING_MESSAGE : closingMessage;
            return QuestionResponse.finished(reaction, closing);
        }
        return QuestionResponse.next(finalNextQuestion, reaction);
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

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLen ? text : text.substring(0, maxLen);
    }

    private record InterviewSnapshot(String resumeText, String experience, String domain, List<Turn> turns, Turn currentTurn) {
    }
}
