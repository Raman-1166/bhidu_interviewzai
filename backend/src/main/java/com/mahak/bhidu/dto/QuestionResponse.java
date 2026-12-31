package com.mahak.bhidu.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuestionResponse(Long id, Boolean done, String question, String domain, String reaction, String closingMessage) {

    public static QuestionResponse started(Long id, String question, String domain) {
        return new QuestionResponse(id, null, question, normalize(domain), null, null);
    }

    public static QuestionResponse next(String question, String reaction) {
        return new QuestionResponse(null, false, question, null, normalize(reaction), null);
    }

    public static QuestionResponse finished(String reaction, String closingMessage) {
        return new QuestionResponse(null, true, null, null, normalize(reaction), normalize(closingMessage));
    }

    private static String normalize(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
