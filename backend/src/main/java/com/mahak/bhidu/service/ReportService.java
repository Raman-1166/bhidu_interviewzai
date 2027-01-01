package com.mahak.bhidu.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.dto.ReportResponse;
import com.mahak.bhidu.exception.InterviewException;
import com.mahak.bhidu.model.Interview;
import com.mahak.bhidu.model.Report;
import com.mahak.bhidu.model.Turn;
import com.mahak.bhidu.repository.InterviewRepository;
import com.mahak.bhidu.repository.ReportRepository;
import com.mahak.bhidu.repository.TurnRepository;
import com.mahak.bhidu.service.DomainCatalogService.DomainBank;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class ReportService {

    private final InterviewRepository interviewRepository;
    private final TurnRepository turnRepository;
    private final ReportRepository reportRepository;
    private final OpenRouterClient openRouterClient;
    private final PromptBuilder promptBuilder;
    private final DomainCatalogService domainCatalogService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public ReportService(
            InterviewRepository interviewRepository,
            TurnRepository turnRepository,
            ReportRepository reportRepository,
            OpenRouterClient openRouterClient,
            PromptBuilder promptBuilder,
            DomainCatalogService domainCatalogService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate) {
        this.interviewRepository = interviewRepository;
        this.turnRepository = turnRepository;
        this.reportRepository = reportRepository;
        this.openRouterClient = openRouterClient;
        this.promptBuilder = promptBuilder;
        this.domainCatalogService = domainCatalogService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    public ReportResponse finishAndGenerateReport(Long interviewId) {
        // Return the saved report if already generated (idempotent, saves OpenRouter quota).
        Optional<ReportResponse> existing = findSavedReport(interviewId);
        if (existing.isPresent()) {
            return existing.get();
        }

        ReportSnapshot snapshot = transactionTemplate.execute(status -> {
            Interview interview = interviewRepository.findById(interviewId)
                    .orElseThrow(() -> new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found."));
            List<Turn> answeredTurns = turnRepository.findByInterviewIdOrderBySeqAsc(interviewId).stream()
                    .filter(turn -> turn.getAnswer() != null && !turn.getAnswer().isBlank())
                    .toList();
            if (answeredTurns.isEmpty()) {
                throw new InterviewException(
                        409,
                        "NO_ANSWERS",
                        "No answers were submitted, so a report cannot be generated.");
            }
            String domain = interview.getDomain() == null ? "" : interview.getDomain();
            List<Turn> allDomainTurns = (interview.getClientId() != null && !interview.getClientId().isBlank() && !domain.isBlank())
                    ? turnRepository.findHistoryByClientIdAndDomain(interview.getClientId(), domain)
                    : answeredTurns;
            return new ReportSnapshot(interview.getExperience(), domain, answeredTurns, allDomainTurns);
        });

        // Call OpenRouter outside the DB transaction so JDBC connections aren't held during HTTP I/O.
        JsonNode raw = openRouterClient.generateJson(
                promptBuilder.buildReportSystemPrompt(snapshot.experience()),
                promptBuilder.buildReportMessages(snapshot.answeredTurns()),
                PromptBuilder.REPORT_RESPONSE_SCHEMA);

        ReportResponse report = mapReport(raw, snapshot.domain(), snapshot.answeredTurns(), snapshot.allDomainTurns());
        String reportJson = writeJson(report);

        try {
            transactionTemplate.executeWithoutResult(status -> {
                Interview interview = interviewRepository.findById(interviewId)
                        .orElseThrow(() -> new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found."));
                if (reportRepository.findByInterviewId(interviewId).isEmpty()) {
                    reportRepository.save(new Report(interview, reportJson));
                }
                interview.setStatus(Interview.STATUS_COMPLETED);
                interviewRepository.save(interview);
            });
            return report;
        } catch (DataIntegrityViolationException ex) {
            // Concurrent /finish call saved the report first; return the persisted copy.
            return findSavedReport(interviewId).orElseThrow(() -> ex);
        }
    }

    public ReportResponse getSavedReport(Long interviewId) {
        if (!interviewRepository.existsById(interviewId)) {
            throw new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found.");
        }
        return findSavedReport(interviewId)
                .orElseThrow(() -> new InterviewException(404, "REPORT_NOT_FOUND", "Report has not been generated yet."));
    }

    private Optional<ReportResponse> findSavedReport(Long interviewId) {
        return reportRepository.findByInterviewId(interviewId).map(this::readJson);
    }

    private ReportResponse mapReport(JsonNode raw, String domain, List<Turn> answeredTurns, List<Turn> allDomainTurns) {
        int overall = clamp(raw.path("overall").asInt(0), 0, 100);
        int technical = clamp(raw.path("technical").asInt(0), 0, 100);
        int communication = clamp(raw.path("communication").asInt(0), 0, 100);
        int relevance = clamp(raw.path("relevance").asInt(0), 0, 100);
        String summary = raw.path("summary").asText("").trim();

        List<String> strengths = readStringList(raw.path("strengths"));
        List<String> gaps = readStringList(raw.path("gaps"));
        List<String> improvements = readStringList(raw.path("improvements"));
        List<String> nextSteps = readStringList(raw.path("nextSteps"));

        JsonNode rawQuestions = raw.path("questions");
        List<ReportResponse.QuestionReport> questionReports = new ArrayList<>();
        for (int i = 0; i < answeredTurns.size(); i++) {
            Turn turn = answeredTurns.get(i);
            JsonNode item = (rawQuestions.isArray() && i < rawQuestions.size()) ? rawQuestions.get(i) : null;
            Integer fallbackScore = turn.getScore();
            Integer score;
            if (isUnanswered(turn)) {
                score = null;
            } else if (item != null && item.has("score") && !item.path("score").isNull()) {
                score = clamp(item.path("score").asInt(fallbackScore == null ? 0 : fallbackScore), 0, 10);
            } else {
                score = fallbackScore == null ? null : clamp(fallbackScore, 0, 10);
            }
            String feedback = item != null ? item.path("feedback").asText("").trim() : "";
            if (feedback.isEmpty() && turn.getFeedback() != null) {
                feedback = turn.getFeedback();
            }
            String better = item != null ? item.path("better").asText("").trim() : "";
            if (better.isEmpty()) {
                better = "-";
            }
            questionReports.add(new ReportResponse.QuestionReport(
                    turn.getQuestion(),
                    turn.getAnswer(),
                    score,
                    feedback,
                    better,
                    turn.getTopic(),
                    turn.getRound()));
        }

        List<ReportResponse.TopicScore> topicScores = computeTopicScores(answeredTurns);
        List<ReportResponse.RoundScore> roundScores = computeRoundScores(answeredTurns);
        List<String> weakTopics = topicScores.stream()
                .filter(ts -> ts.score() < 60)
                .map(ReportResponse.TopicScore::topic)
                .toList();
        List<String> uncoveredTopics = computeUncoveredTopics(domain, allDomainTurns);

        return new ReportResponse(
                overall,
                technical,
                communication,
                relevance,
                summary,
                strengths,
                gaps,
                improvements,
                nextSteps,
                questionReports,
                topicScores,
                roundScores,
                weakTopics,
                uncoveredTopics);
    }

    static List<ReportResponse.RoundScore> computeRoundScores(List<Turn> turns) {
        Map<String, List<Integer>> scoresByRound = new LinkedHashMap<>();
        for (Turn turn : turns) {
            if (turn.getRound() == null || turn.getRound().isBlank() || "Introduction".equalsIgnoreCase(turn.getRound().trim())) {
                continue;
            }
            if (isUnanswered(turn) || turn.getScore() == null) {
                continue;
            }
            String round = turn.getRound().trim();
            scoresByRound.computeIfAbsent(round, k -> new ArrayList<>()).add(clamp(turn.getScore(), 0, 10));
        }
        List<ReportResponse.RoundScore> result = new ArrayList<>();
        scoresByRound.forEach((round, scores) -> {
            double avg = scores.stream().mapToInt(Integer::intValue).average().orElse(0.0);
            result.add(new ReportResponse.RoundScore(round, (int) Math.round(avg * 10.0), scores.size()));
        });
        return result;
    }

    static List<ReportResponse.TopicScore> computeTopicScores(List<Turn> turns) {
        Map<String, List<Integer>> scoresByTopic = new LinkedHashMap<>();
        for (Turn turn : turns) {
            if (turn.getTopic() == null || turn.getTopic().isBlank() || "Introduction".equalsIgnoreCase(turn.getTopic().trim())) {
                continue;
            }
            // Never count unanswered or unscored turns as 0 in topic averages.
            if (isUnanswered(turn) || turn.getScore() == null) {
                continue;
            }
            String topic = turn.getTopic().trim();
            scoresByTopic.computeIfAbsent(topic, k -> new ArrayList<>()).add(clamp(turn.getScore(), 0, 10));
        }
        List<ReportResponse.TopicScore> result = new ArrayList<>();
        scoresByTopic.forEach((topic, scores) -> {
            double avg = scores.stream().mapToInt(Integer::intValue).average().orElse(0.0);
            result.add(new ReportResponse.TopicScore(topic, (int) Math.round(avg * 10.0), scores.size()));
        });
        return result;
    }

    private List<String> computeUncoveredTopics(String domain, List<Turn> allDomainTurns) {
        Optional<DomainBank> bankOpt = domainCatalogService.findBank(domain);
        if (bankOpt.isEmpty()) {
            return List.of();
        }
        Set<String> covered = new HashSet<>();
        for (Turn turn : allDomainTurns) {
            if (turn.getTopic() == null || turn.getTopic().isBlank() || isUnanswered(turn)) {
                continue;
            }
            covered.add(turn.getTopic().trim().toLowerCase(Locale.ROOT));
        }
        return bankOpt.get().topicNames().stream()
                .filter(name -> !covered.contains(name.toLowerCase(Locale.ROOT)))
                .toList();
    }

    static boolean isUnanswered(Turn turn) {
        if (turn == null || turn.getAnswer() == null) {
            return true;
        }
        String trimmed = turn.getAnswer().trim();
        return trimmed.isEmpty() || "(no answer)".equalsIgnoreCase(trimmed);
    }

    private List<String> readStringList(JsonNode node) {
        List<String> items = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode entry : node) {
                String value = entry.asText("").trim();
                if (!value.isEmpty()) {
                    items.add(value);
                }
            }
        }
        return items;
    }

    private String writeJson(ReportResponse report) {
        try {
            return objectMapper.writeValueAsString(report);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize interview report.", ex);
        }
    }

    private ReportResponse readJson(Report report) {
        try {
            return objectMapper.readValue(report.getReportJson(), ReportResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to read stored interview report.", ex);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record ReportSnapshot(String experience, String domain, List<Turn> answeredTurns, List<Turn> allDomainTurns) {
    }
}
