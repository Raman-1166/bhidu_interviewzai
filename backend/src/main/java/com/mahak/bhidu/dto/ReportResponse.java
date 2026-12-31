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
        List<QuestionReport> questions) {

    public record QuestionReport(
            String question,
            String answer,
            int score,
            String feedback,
            String better) {
    }
}
