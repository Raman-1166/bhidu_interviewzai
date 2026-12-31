package com.mahak.bhidu.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.dto.StatusResponse;
import com.mahak.bhidu.service.GeminiClient;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusControllerTest {

    @Test
    void reportsNotReadyWhenKeyIsBlank() {
        GeminiClient client = new GeminiClient(new ObjectMapper(), "", "gemini-3.5-flash-lite", "https://generativelanguage.googleapis.com/v1beta", 5, 0);
        StatusController controller = new StatusController(client);

        StatusResponse response = controller.status();
        assertFalse(response.ready());
        assertEquals("missing_api_key", response.status());
    }

    @Test
    void reportsReadyWhenKeyIsPresentWithoutCallingGemini() {
        GeminiClient client = new GeminiClient(new ObjectMapper(), "dummy-test-key", "gemini-3.5-flash-lite", "http://127.0.0.1:1/v1beta", 1, 0);
        StatusController controller = new StatusController(client);

        StatusResponse response = controller.status();
        assertTrue(response.ready());
        assertEquals("ok", response.status());
    }
}
