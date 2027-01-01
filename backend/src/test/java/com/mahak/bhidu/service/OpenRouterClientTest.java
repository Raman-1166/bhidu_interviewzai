package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.exception.AiException;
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

class OpenRouterClientTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    private String startServer(
            int[] statuses,
            String[] bodies,
            AtomicInteger calls,
            AtomicReference<String> authHeader,
            AtomicReference<String> requestPath,
            AtomicReference<String> requestBody) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            int idx = Math.min(calls.getAndIncrement(), statuses.length - 1);
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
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
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/api/v1";
    }

    @Test
    void usesBearerAuthChatCompletionsAndMapsModelRoleToAssistant() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String response = """
                {
                  "choices": [{
                    "message": { "role": "assistant", "content": "Hello from Bhidu!" }
                  }]
                }
                """;
        String baseUrl = startServer(new int[]{200}, new String[]{response}, calls, auth, path, body);

        OpenRouterClient client = new OpenRouterClient(
                mapper, "sk-or-test-key", OpenRouterClient.DEFAULT_MODEL, baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        String reply = client.generateText(
                "System prompt",
                List.of(new OpenRouterClient.Message("model", "prev question"), new OpenRouterClient.Message("user", "Say hello")));

        assertTrue(client.isConfigured());
        assertEquals("Hello from Bhidu!", reply);
        assertEquals("Bearer sk-or-test-key", auth.get());
        assertEquals("/api/v1/chat/completions", path.get());
        assertTrue(body.get().contains("\"role\":\"assistant\""));
        assertTrue(body.get().contains("\"model\":\"" + OpenRouterClient.DEFAULT_MODEL + "\""));
        assertEquals(1, calls.get());
    }

    @Test
    void stripsCodeFencesAndRetriesOn429() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String rateLimit = "{\"error\":{\"message\":\"Rate limit hit\"}}";
        String okJson = """
                {
                  "choices": [{
                    "message": { "content": "```json\\n{\\"ok\\":true,\\"score\\":8}\\n```" }
                  }]
                }
                """;
        String baseUrl = startServer(new int[]{429, 200}, new String[]{rateLimit, okJson}, calls, auth, path, body);

        OpenRouterClient client = new OpenRouterClient(
                mapper, "sk-or-test-key", OpenRouterClient.DEFAULT_MODEL, baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        JsonNode json = client.generateJson(
                "Return JSON",
                List.of(new OpenRouterClient.Message("user", "test")),
                Map.of("type", "OBJECT", "properties", Map.of("ok", Map.of("type", "BOOLEAN"))));

        assertTrue(json.path("ok").asBoolean());
        assertEquals(8, json.path("score").asInt());
        assertEquals(2, calls.get());
        assertTrue(body.get().contains("\"response_format\":{\"type\":\"json_object\"}"));
    }

    @Test
    void fallsBackWhenModelRejectsResponseFormat() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String rejectFormat = "{\"error\":{\"message\":\"response_format json_object is not supported\"}}";
        String okJson = "{\"choices\":[{\"message\":{\"content\":\"Sure! {\\\"ok\\\":true}\"}}]}";
        String baseUrl = startServer(new int[]{400, 200}, new String[]{rejectFormat, okJson}, calls, auth, path, body);

        OpenRouterClient client = new OpenRouterClient(
                mapper, "sk-or-test-key", OpenRouterClient.DEFAULT_MODEL, baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        JsonNode json = client.generateJson("Return JSON", List.of(new OpenRouterClient.Message("user", "test")), Map.of());

        assertTrue(json.path("ok").asBoolean());
        assertEquals(2, calls.get());
        assertFalse(body.get().contains("response_format"));
        assertTrue(body.get().contains("\"reasoning\":{\"enabled\":false}"));
    }

    @Test
    void fallsBackWhenModelRejectsReasoningOption() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        String rejectReasoning = "{\"error\":{\"message\":\"Parameter reasoning is not supported by this model\"}}";
        String okJson = "{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}";
        String baseUrl = startServer(new int[]{400, 200}, new String[]{rejectReasoning, okJson}, calls, auth, path, body);

        OpenRouterClient client = new OpenRouterClient(
                mapper, "sk-or-test-key", OpenRouterClient.DEFAULT_MODEL, baseUrl, Duration.ofSeconds(5), 2, ms -> {});
        JsonNode json = client.generateJson("Return JSON", List.of(new OpenRouterClient.Message("user", "test")), Map.of());

        assertTrue(json.path("ok").asBoolean());
        assertEquals(2, calls.get());
        assertFalse(body.get().contains("reasoning"));
        assertTrue(body.get().contains("\"response_format\":{\"type\":\"json_object\"}"));
    }

    @Test
    void failsFastWhenApiKeyMissing() {
        OpenRouterClient client = new OpenRouterClient(
                mapper, "", OpenRouterClient.DEFAULT_MODEL, "http://127.0.0.1:1/api/v1", Duration.ofSeconds(2), 1, ms -> {});
        assertFalse(client.isConfigured());
        AiException ex = assertThrows(AiException.class, () -> client.generateText("hi"));
        assertEquals(503, ex.getStatus());
        assertEquals("MISSING_API_KEY", ex.getCode());
    }

    @Test
    void maps401And402And404AndDailyLimitAndBadJsonClearly() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();

        String url401 = startServer(new int[]{401}, new String[]{"{\"error\":{\"message\":\"Invalid key\"}}"}, calls, auth, path, body);
        AiException e401 = assertThrows(AiException.class, () ->
                new OpenRouterClient(mapper, "bad", OpenRouterClient.DEFAULT_MODEL, url401, Duration.ofSeconds(5), 1, ms -> {}).generateText("hi"));
        assertEquals("INVALID_API_KEY", e401.getCode());
        assertTrue(e401.getMessage().contains("OPENROUTER_API_KEY"));
        server.stop(0);

        calls.set(0);
        String url402 = startServer(new int[]{402}, new String[]{"{\"error\":{\"message\":\"Insufficient credits\"}}"}, calls, auth, path, body);
        AiException e402 = assertThrows(AiException.class, () ->
                new OpenRouterClient(mapper, "k", OpenRouterClient.DEFAULT_MODEL, url402, Duration.ofSeconds(5), 1, ms -> {}).generateText("hi"));
        assertEquals(402, e402.getStatus());
        assertEquals("INSUFFICIENT_CREDITS", e402.getCode());
        server.stop(0);

        calls.set(0);
        String url404 = startServer(new int[]{404}, new String[]{"{\"error\":{\"message\":\"Model not found\"}}"}, calls, auth, path, body);
        AiException e404 = assertThrows(AiException.class, () ->
                new OpenRouterClient(mapper, "k", "bad/model", url404, Duration.ofSeconds(5), 1, ms -> {}).generateText("hi"));
        assertEquals("MODEL_NOT_FOUND", e404.getCode());
        assertTrue(e404.getMessage().contains("bad/model"));
        server.stop(0);

        calls.set(0);
        String urlDaily = startServer(new int[]{429}, new String[]{"{\"error\":{\"message\":\"Rate limit exceeded: free-models-per-day\"}}"}, calls, auth, path, body);
        AiException eDaily = assertThrows(AiException.class, () ->
                new OpenRouterClient(mapper, "k", OpenRouterClient.DEFAULT_MODEL, urlDaily, Duration.ofSeconds(5), 2, ms -> {}).generateText("hi"));
        assertEquals(429, eDaily.getStatus());
        assertEquals("DAILY_LIMIT_REACHED", eDaily.getCode());
        assertEquals(1, calls.get());
        server.stop(0);

        calls.set(0);
        String urlBadJson = startServer(new int[]{200}, new String[]{"{\"choices\":[{\"message\":{\"content\":\"not json\"}}]}"}, calls, auth, path, body);
        AiException eJson = assertThrows(AiException.class, () ->
                new OpenRouterClient(mapper, "k", OpenRouterClient.DEFAULT_MODEL, urlBadJson, Duration.ofSeconds(5), 1, ms -> {})
                        .generateJson("Return JSON", List.of(new OpenRouterClient.Message("user", "hi")), Map.of()));
        assertEquals(502, eJson.getStatus());
        assertEquals("INVALID_JSON", eJson.getCode());
        assertEquals(2, calls.get());
        server.stop(0);

        calls.set(0);
        String urlMissingFields = startServer(
                new int[]{200, 200},
                new String[]{
                        "{\"choices\":[{\"message\":{\"content\":\"{}\"}}]}",
                        "{\"choices\":[{\"message\":{\"content\":\"{\\\"overall\\\":75,\\\"summary\\\":\\\"Good\\\"}\"}}]}"
                },
                calls, auth, path, body);
        JsonNode recovered = new OpenRouterClient(mapper, "k", OpenRouterClient.DEFAULT_MODEL, urlMissingFields, Duration.ofSeconds(5), 2, ms -> {})
                .generateJson("Return JSON", List.of(new OpenRouterClient.Message("user", "hi")),
                        Map.of("type", "object", "required", List.of("overall", "summary")));
        assertEquals(75, recovered.path("overall").asInt());
        assertEquals(2, calls.get());
    }
}
