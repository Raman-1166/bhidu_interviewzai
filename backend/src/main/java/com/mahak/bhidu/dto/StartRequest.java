package com.mahak.bhidu.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartRequest(
        @NotBlank(message = "Resume text is required.")
        @Size(min = 80, max = 20000, message = "Resume text must be between 80 and 20,000 characters.")
        String resumeText,

        @NotBlank(message = "Experience level is required.")
        @Size(max = 40, message = "Experience level is too long.")
        String experience,

        @Size(max = 80, message = "Domain is too long.")
        String domain) {

    public StartRequest(String resumeText, String experience) {
        this(resumeText, experience, null);
    }
}
