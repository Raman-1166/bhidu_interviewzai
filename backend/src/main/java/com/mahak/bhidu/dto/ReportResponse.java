package com.mahak.bhidu.dto;

import java.util.List;

public record ReportResponse(
        int overall,
        int technical,
        int communication,
        int relevance,
        String summary,
        List<String> strengths,
        List<String> gaps,
        List<String> improvements,
        List<String> nextSteps,
        List<QuestionReport> questions,
        List<TopicScore> topicScores,
        List<RoundScore> roundScores,
        List<String> weakTopics,
        List<String> uncoveredTopics) {

    public record QuestionReport(
            String question,
            String answer,
            Integer score,
            String feedback,
            String better,
            String topic,
            String round) {
    }

    public record TopicScore(
            String topic,
            int score,
            int questionsAsked) {
    }

    public record RoundScore(
            String round,
            int score,
            int questionsAsked) {
    }
}
