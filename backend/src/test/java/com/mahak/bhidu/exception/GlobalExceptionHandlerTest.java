package com.mahak.bhidu.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsGeminiAndInterviewExceptionsToCleanJson() {
        ResponseEntity<GlobalExceptionHandler.ApiError> gemini = handler.handleGemini(
                new GeminiException(429, "RATE_LIMITED", "Gemini rate limit reached. Please wait a moment and try again."));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, gemini.getStatusCode());
        assertEquals("RATE_LIMITED", gemini.getBody().code());
        assertNotNull(gemini.getBody().timestamp());

        ResponseEntity<GlobalExceptionHandler.ApiError> missing = handler.handleInterview(
                new InterviewException(404, "INTERVIEW_NOT_FOUND", "Interview not found."));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
        assertEquals("INTERVIEW_NOT_FOUND", missing.getBody().code());
    }

    @Test
    void mapsMalformedJsonTo400AndHidesUnexpectedInternalDetails() {
        ResponseEntity<GlobalExceptionHandler.ApiError> badJson = handler.handleUnreadableBody(
                new HttpMessageNotReadableException("bad", (org.springframework.http.HttpInputMessage) null));
        assertEquals(HttpStatus.BAD_REQUEST, badJson.getStatusCode());
        assertEquals("INVALID_REQUEST", badJson.getBody().code());

        ResponseEntity<GlobalExceptionHandler.ApiError> internal = handler.handleUnexpected(
                new RuntimeException("secret-db-password-leak"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, internal.getStatusCode());
        assertEquals("INTERNAL_ERROR", internal.getBody().code());
        assertFalse(internal.getBody().message().contains("secret-db-password-leak"));

        ResponseEntity<GlobalExceptionHandler.ApiError> missingStatic = handler.handleNotFound(
                new NoResourceFoundException(HttpMethod.GET, "favicon.ico"));
        assertEquals(HttpStatus.NOT_FOUND, missingStatic.getStatusCode());
        assertEquals("NOT_FOUND", missingStatic.getBody().code());
    }
}
