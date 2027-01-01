package com.mahak.bhidu.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.dto.StatusResponse;
import com.mahak.bhidu.service.OpenRouterClient;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusControllerTest {

    @Test
    void reportsNotReadyWhenKeyIsBlank() {
        OpenRouterClient client = new OpenRouterClient(
                new ObjectMapper(), "", OpenRouterClient.DEFAULT_MODEL, OpenRouterClient.DEFAULT_BASE_URL, 5, 0, "", "Bhidu");
        StatusController controller = new StatusController(client);

        StatusResponse response = controller.status();
        assertFalse(response.ready());
        assertEquals("missing_api_key", response.status());
    }

    @Test
    void reportsReadyWhenKeyIsPresentWithoutCallingOpenRouter() {
        OpenRouterClient client = new OpenRouterClient(
                new ObjectMapper(), "dummy-test-key", OpenRouterClient.DEFAULT_MODEL, "http://127.0.0.1:1/api/v1", 1, 0, "", "Bhidu");
        StatusController controller = new StatusController(client);

        StatusResponse response = controller.status();
        assertTrue(response.ready());
        assertEquals("ok", response.status());
    }
}
