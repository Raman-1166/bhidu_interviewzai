package com.mahak.bhidu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StartRequest(
        @NotBlank(message = "Resume text is required.")
        @Size(min = 80, max = 20000, message = "Resume text must be between 80 and 20,000 characters.")
        String resumeText,

        @NotBlank(message = "Experience level is required.")
        @Size(max = 40, message = "Experience level is too long.")
        String experience,

        @Size(max = 80, message = "Domain is too long.")
        String domain,

        @Size(max = 80, message = "Topic is too long.")
        String focusTopic,

        @Size(max = 64, message = "Client ID is too long.")
        @Pattern(regexp = "^[a-zA-Z0-9-]*$", message = "Client ID contains invalid characters.")
        String clientId,

        @Size(max = 24, message = "Interview round is too long.")
        String interviewRound) {

    public StartRequest(String resumeText, String experience) {
        this(resumeText, experience, null, null, null, null);
    }

    public StartRequest(String resumeText, String experience, String domain) {
        this(resumeText, experience, domain, null, null, null);
    }

    public StartRequest(String resumeText, String experience, String domain, String focusTopic, String clientId) {
        this(resumeText, experience, domain, focusTopic, clientId, null);
    }
}
