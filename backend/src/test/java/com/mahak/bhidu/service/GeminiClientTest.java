package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.exception.GeminiException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeminiClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String startServer(int[] statuses, String[] bodies, AtomicInteger calls, AtomicReference<String> apiKeyHeader, AtomicReference<String> requestPath, AtomicReference<String> requestBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int idx = Math.min(calls.getAndIncrement(), statuses.length - 1);
            apiKeyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            requestPath.set(exchange.getRequestURI().toString());
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = bodies[idx].getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(statuses[idx], bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1beta";
    }

    @Test
    void usesHeaderAuthAndSkipsThoughtParts() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String response = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [
                        { "thought": true, "text": "internal reasoning" },
                        { "text": "Hello from Bhidu!" }
                      ]
                    }
                  }]
                }
                """;
        String baseUrl = startServer(new int[]{200}, new String[]{response}, calls, header, path, body);

        GeminiClient client = new GeminiClient(mapper, "test-dummy-key", "gemini-3.5-flash-lite", baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        String reply = client.generateText("Say hello");

        assertTrue(client.isConfigured());
        assertEquals("Hello from Bhidu!", reply);
        assertEquals("test-dummy-key", header.get());
        assertEquals("/v1beta/models/gemini-3.5-flash-lite:generateContent", path.get());
        assertFalse(path.get().contains("key="));
        assertEquals(1, calls.get());
    }

    @Test
    void retriesOn429AndReturnsParsedJson() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String rateLimited = """
                { "error": { "message": "Quota exceeded" } }
                """;
        String okJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [
                        { "text": "```json\\n{\\"ok\\":true,\\"score\\":8}\\n```" }
                      ]
                    }
                  }]
                }
                """;
        String baseUrl = startServer(new int[]{429, 200}, new String[]{rateLimited, okJson}, calls, header, path, body);

        GeminiClient client = new GeminiClient(mapper, "test-dummy-key", "gemini-3.5-flash-lite", baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        JsonNode json = client.generateJson(
                "Return JSON",
                List.of(new GeminiClient.Message("user", "test")),
                Map.of("type", "OBJECT", "properties", Map.of("ok", Map.of("type", "BOOLEAN"), "score", Map.of("type", "INTEGER"))));

        assertTrue(json.path("ok").asBoolean());
        assertEquals(8, json.path("score").asInt());
        assertEquals(2, calls.get());
        assertTrue(body.get().contains("\"responseMimeType\":\"application/json\""));
    }

    @Test
    void retriesOnInvalidJsonThenSucceeds() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String badJson = """
                { "candidates": [{ "content": { "parts": [{ "text": "not valid json" }] } }] }
                """;
        String goodJson = """
                { "candidates": [{ "content": { "parts": [{ "text": "{\\"ok\\":true}" }] } }] }
                """;
        String baseUrl = startServer(new int[]{200, 200}, new String[]{badJson, goodJson}, calls, header, path, body);

        GeminiClient client = new GeminiClient(mapper, "test-dummy-key", "gemini-3.5-flash-lite", baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        JsonNode json = client.generateJson("Return JSON", List.of(new GeminiClient.Message("user", "test")), Map.of());

        assertTrue(json.path("ok").asBoolean());
        assertEquals(2, calls.get());
    }

    @Test
    void failsFastWhenApiKeyMissing() {
        GeminiClient client = new GeminiClient(mapper, "", "gemini-3.5-flash-lite", "http://127.0.0.1:1/v1beta", Duration.ofSeconds(2), 1, ms -> {});
        assertFalse(client.isConfigured());
        GeminiException ex = assertThrows(GeminiException.class, () -> client.generateText("hi"));
        assertEquals(503, ex.getStatus());
        assertEquals("MISSING_API_KEY", ex.getCode());
    }

    @Test
    void maps403ToInvalidApiKey() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String forbidden = """
                { "error": { "message": "API key not valid" } }
                """;
        String baseUrl = startServer(new int[]{403}, new String[]{forbidden}, calls, header, path, body);

        GeminiClient client = new GeminiClient(mapper, "bad-key", "gemini-3.5-flash-lite", baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        GeminiException ex = assertThrows(GeminiException.class, () -> client.generateText("hi"));

        assertEquals("INVALID_API_KEY", ex.getCode());
        assertEquals(1, calls.get());
    }

    @Test
    void mapsExhausted429ToRateLimitedAndExhaustedBadJsonToInvalidJson() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> header = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String baseUrl = startServer(
                new int[]{429},
                new String[]{"{\"error\":{\"message\":\"Quota exceeded\"}}"},
                calls, header, path, body);

        GeminiClient rateClient = new GeminiClient(mapper, "test-key", "gemini-3.5-flash-lite", baseUrl, Duration.ofSeconds(5), 1, ms -> {});
        GeminiException rateEx = assertThrows(GeminiException.class, () -> rateClient.generateText("hi"));
        assertEquals(429, rateEx.getStatus());
        assertEquals("RATE_LIMITED", rateEx.getCode());
        assertEquals(2, calls.get());

        server.stop(0);
        calls.set(0);
        String jsonBaseUrl = startServer(
                new int[]{200},
                new String[]{"{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"still not json\"}]}}]}"},
                calls, header, path, body);

        GeminiClient jsonClient = new GeminiClient(mapper, "test-key", "gemini-3.5-flash-lite", jsonBaseUrl, Duration.ofSeconds(5), 1, ms -> {});
        GeminiException jsonEx = assertThrows(
                GeminiException.class,
                () -> jsonClient.generateJson("Return JSON", List.of(new GeminiClient.Message("user", "hi")), Map.of()));
        assertEquals(502, jsonEx.getStatus());
        assertEquals("INVALID_JSON", jsonEx.getCode());
        assertEquals(2, calls.get());
    }
}
