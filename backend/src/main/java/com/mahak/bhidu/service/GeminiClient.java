package com.mahak.bhidu.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.exception.GeminiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

@Service
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    public record Message(String role, String text) {
    }

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int maxRetries;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final LongConsumer sleeper;

    @Autowired
    public GeminiClient(
            ObjectMapper objectMapper,
            @Value("${gemini.api.key:}") String apiKey,
            @Value("${gemini.model:gemini-3.5-flash-lite}") String model,
            @Value("${gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
            @Value("${gemini.timeout-seconds:30}") int timeoutSeconds,
            @Value("${gemini.max-retries:2}") int maxRetries) {
        this(
                objectMapper,
                apiKey,
                model,
                baseUrl,
                Duration.ofSeconds(Math.max(1, timeoutSeconds)),
                Math.max(0, maxRetries),
                GeminiClient::sleepQuietly);
    }

    GeminiClient(
            ObjectMapper objectMapper,
            String apiKey,
            String model,
            String baseUrl,
            Duration timeout,
            int maxRetries,
            LongConsumer sleeper) {
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? "gemini-3.5-flash-lite" : model.trim();
        this.baseUrl = stripTrailingSlash(baseUrl);
        this.maxRetries = Math.max(0, maxRetries);
        this.sleeper = sleeper;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public String getModel() {
        return model;
    }

    public String generateText(String prompt) {
        return generateText(null, List.of(new Message("user", prompt)));
    }

    public String generateText(String systemInstruction, List<Message> messages) {
        Map<String, Object> body = buildRequestBody(systemInstruction, messages, null);
        return executeWithRetries(body);
    }

    public JsonNode generateJson(String systemInstruction, List<Message> messages, Map<String, Object> responseSchema) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("responseMimeType", "application/json");
        if (responseSchema != null && !responseSchema.isEmpty()) {
            generationConfig.put("responseSchema", responseSchema);
        }
        Map<String, Object> body = buildRequestBody(systemInstruction, messages, generationConfig);

        int attempts = maxRetries + 1;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            String raw = executeWithRetries(body);
            String cleaned = stripCodeFences(raw);
            try {
                return objectMapper.readTree(cleaned);
            } catch (JsonProcessingException ex) {
                log.warn("Gemini returned invalid JSON on attempt {}/{}", attempt, attempts);
                if (attempt == attempts) {
                    throw new GeminiException(
                            502,
                            "INVALID_JSON",
                            "Gemini returned an invalid JSON response. Please try again.",
                            ex);
                }
            }
        }
        throw new GeminiException(502, "INVALID_JSON", "Gemini returned an invalid JSON response. Please try again.");
    }

    private Map<String, Object> buildRequestBody(
            String systemInstruction,
            List<Message> messages,
            Map<String, Object> generationConfig) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            body.put("system_instruction", Map.of("parts", List.of(Map.of("text", systemInstruction))));
        }
        List<Map<String, Object>> contents = messages.stream()
                .map(msg -> Map.<String, Object>of(
                        "role", "assistant".equals(msg.role()) || "model".equals(msg.role()) ? "model" : "user",
                        "parts", List.of(Map.of("text", msg.text() == null ? "" : msg.text()))))
                .toList();
        body.put("contents", contents);
        if (generationConfig != null && !generationConfig.isEmpty()) {
            body.put("generationConfig", generationConfig);
        }
        return body;
    }

    private String executeWithRetries(Map<String, Object> body) {
        if (!isConfigured()) {
            throw new GeminiException(503, "MISSING_API_KEY", "GEMINI_API_KEY is not configured on the server.");
        }

        String endpoint = baseUrl + "/models/" + model + ":generateContent";
        int attempts = maxRetries + 1;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                String responseBody = restClient.post()
                        .uri(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("x-goog-api-key", apiKey)
                        .body(body)
                        .retrieve()
                        .body(String.class);
                return extractText(responseBody);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                if (status == 429) {
                    if (attempt < attempts) {
                        long waitMs = retryDelayMs(ex, attempt);
                        log.warn("Gemini rate limited (HTTP 429); retrying attempt {}/{} in {} ms", attempt + 1, attempts, waitMs);
                        sleeper.accept(waitMs);
                        continue;
                    }
                    throw new GeminiException(
                            429,
                            "RATE_LIMITED",
                            "Gemini rate limit reached. Please wait a moment and try again.",
                            ex);
                }
                if (status >= 500 && status < 600 && attempt < attempts) {
                    long waitMs = retryDelayMs(ex, attempt);
                    log.warn("Gemini server error (HTTP {}); retrying attempt {}/{} in {} ms", status, attempt + 1, attempts, waitMs);
                    sleeper.accept(waitMs);
                    continue;
                }
                throw mapHttpError(status, ex);
            } catch (ResourceAccessException ex) {
                boolean isTimeout = hasTimeoutCause(ex);
                if (isTimeout) {
                    if (attempt < attempts) {
                        log.warn("Gemini request timed out; retrying attempt {}/{}", attempt + 1, attempts);
                        continue;
                    }
                    throw new GeminiException(
                            504,
                            "TIMEOUT",
                            "Gemini took too long to respond. Please try again.",
                            ex);
                }
                throw new GeminiException(
                        502,
                        "UPSTREAM_ERROR",
                        "Could not reach Gemini API. Please check the server connection.",
                        ex);
            }
        }

        throw new GeminiException(502, "UPSTREAM_ERROR", "Gemini request failed after retries.");
    }

    private String extractText(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new GeminiException(502, "EMPTY_RESPONSE", "Gemini returned an empty response.");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(responseBody);
        } catch (JsonProcessingException ex) {
            throw new GeminiException(502, "INVALID_JSON", "Gemini returned an unreadable response payload.", ex);
        }

        JsonNode candidate = root.path("candidates").path(0);
        JsonNode parts = candidate.path("content").path("parts");
        StringBuilder sb = new StringBuilder();
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.path("thought").asBoolean(false)) {
                    continue;
                }
                JsonNode textNode = part.get("text");
                if (textNode != null && textNode.isTextual()) {
                    sb.append(textNode.asText());
                }
            }
        }

        String text = sb.toString().trim();
        if (text.isEmpty()) {
            String reason = candidate.path("finishReason").asText("");
            if (reason.isEmpty()) {
                reason = root.path("promptFeedback").path("blockReason").asText("Empty response");
            }
            throw new GeminiException(502, "EMPTY_RESPONSE", "No response from Gemini (" + reason + ").");
        }
        return text;
    }

    private GeminiException mapHttpError(int status, RestClientResponseException ex) {
        String upstreamDetail = extractErrorMessage(ex.getResponseBodyAsString());
        if (status == 401 || status == 403 || (status == 400 && upstreamDetail.toLowerCase().contains("api key"))) {
            return new GeminiException(
                    502,
                    "INVALID_API_KEY",
                    "Gemini API key was rejected. Please check GEMINI_API_KEY on the server.",
                    ex);
        }
        if (status == 404) {
            return new GeminiException(
                    502,
                    "MODEL_NOT_FOUND",
                    "Gemini model '" + model + "' was not found or is unavailable for this key.",
                    ex);
        }
        String suffix = upstreamDetail.isEmpty() ? "" : ": " + upstreamDetail;
        return new GeminiException(502, "UPSTREAM_ERROR", "Gemini API error (HTTP " + status + ")" + suffix, ex);
    }

    private String extractErrorMessage(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        try {
            JsonNode msg = objectMapper.readTree(raw).path("error").path("message");
            return msg.isTextual() ? msg.asText().trim() : "";
        } catch (JsonProcessingException ex) {
            return "";
        }
    }

    private long retryDelayMs(RestClientResponseException ex, int attempt) {
        String retryAfter = ex.getResponseHeaders() == null ? null : ex.getResponseHeaders().getFirst("Retry-After");
        if (retryAfter != null && !retryAfter.isBlank()) {
            try {
                long seconds = Long.parseLong(retryAfter.trim());
                return Math.min(Math.max(seconds, 1) * 1000L, 5000L);
            } catch (NumberFormatException ignored) {
                // Fall back to short exponential backoff
            }
        }
        return Math.min(500L * (1L << (attempt - 1)), 4000L);
    }

    private static boolean hasTimeoutCause(Throwable ex) {
        Throwable cur = ex;
        while (cur != null) {
            if (cur instanceof HttpTimeoutException || cur instanceof java.net.SocketTimeoutException) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private static String stripCodeFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline >= 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private static String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "https://generativelanguage.googleapis.com/v1beta";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
