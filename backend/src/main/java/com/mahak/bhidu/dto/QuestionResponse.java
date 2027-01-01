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
        Boolean followUp,
        String reaction,
        String closingMessage,
        String notice) {

    public static QuestionResponse started(Long id, String question, String domain) {
        return started(id, question, domain, null, null, null, null);
    }

    public static QuestionResponse started(Long id, String question, String domain, String focusTopic, String currentTopic) {
        return started(id, question, domain, focusTopic, currentTopic, null, null);
    }

    public static QuestionResponse started(
            Long id,
            String question,
            String domain,
            String focusTopic,
            String currentTopic,
            String round,
            String interviewRound) {
        return new QuestionResponse(id, null, question, normalize(domain), normalize(focusTopic), normalize(currentTopic), normalize(round), normalize(interviewRound), null, null, null, null);
    }

    public static QuestionResponse next(String question, String reaction) {
        return next(question, reaction, null, null, false, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic) {
        return next(question, reaction, currentTopic, null, false, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp) {
        return next(question, reaction, currentTopic, round, followUp, null);
    }

    public static QuestionResponse next(String question, String reaction, String currentTopic, String round, boolean followUp, String notice) {
        return new QuestionResponse(null, false, question, null, null, normalize(currentTopic), normalize(round), null, followUp ? Boolean.TRUE : null, normalize(reaction), null, normalize(notice));
    }

    public static QuestionResponse finished(String reaction, String closingMessage) {
        return new QuestionResponse(null, true, null, null, null, null, null, null, null, normalize(reaction), normalize(closingMessage), null);
    }

    private static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
