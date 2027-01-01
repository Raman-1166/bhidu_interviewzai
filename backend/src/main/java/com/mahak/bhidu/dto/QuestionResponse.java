package com.mahak.bhidu.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionResponse(
        Long id,
        Boolean done,
        String question,
        String domain,
        String focusTopic,
        String currentTopic,
        String round,
        String interviewRound,
        String difficulty,
        Boolean followUp,
        String reaction,
        String verdict,
        String feedback,
        String closingMessage,
        String notice) {

    public static QuestionResponse started(Long id, String question, String domain) {
        return started(id, question, domain, null, null, null, null, null);
    }

    public static QuestionResponse started(Long id, String question, String domain, String focusTopic, String currentTopic) {
        return started(id, question, domain, focusTopic, currentTopic, null, null, null);
    }

    public static QuestionResponse started(
            Long id,
            String question,
            String domain,
            String focusTopic,
            String currentTopic,
            String round,
            String interviewRound) {
        return started(id, question, domain, focusTopic, currentTopic, round, interviewRound, null);
    }

    public static QuestionResponse started(
            Long id,
            String question,
            String domain,
            String focusTopic,
            String currentTopic,
            String round,
            String interviewRound,
            String difficulty) {
        return new QuestionResponse(id, null, question, normalize(domain), normalize(focusTopic), normalize(currentTopic), normalize(round), normalize(interviewRound), normalize(difficulty), null, null, null, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction) {
        return next(question, reaction, null, null, false, null, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic) {
        return next(question, reaction, currentTopic, null, false, null, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp) {
        return next(question, reaction, currentTopic, round, followUp, null, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp, String notice) {
        return next(question, reaction, currentTopic, round, followUp, notice, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp, String notice, String difficulty) {
        return next(question, reaction, currentTopic, round, followUp, notice, difficulty, null, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp, String notice, String difficulty, String verdict, String feedback) {
        return new QuestionResponse(null, false, question, null, null, normalize(currentTopic), normalize(round), null, normalize(difficulty), followUp ? Boolean.TRUE : null, normalize(reaction), normalize(verdict), normalize(feedback), null, normalize(notice));
    }

    public static QuestionResponse finished(String reaction, String closingMessage) {
        return finished(reaction, closingMessage, null, null);
    }

    public static QuestionResponse finished(String reaction, String closingMessage, String verdict, String feedback) {
        return new QuestionResponse(null, true, null, null, null, null, null, null, null, null, normalize(reaction), normalize(verdict), normalize(feedback), normalize(closingMessage), null);
    }

    private static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
