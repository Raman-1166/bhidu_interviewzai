package com.mahak.bhidu.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.exception.AiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongConsumer;

@Service
public class OpenRouterClient {

    public static final String DEFAULT_MODEL = "nvidia/nemotron-3.5-lightning:free";
    public static final String DEFAULT_BASE_URL = "https://openrouter.ai/api/v1";

    private static final Logger log = LoggerFactory.getLogger(OpenRouterClient.class);

    public record Message(String role, String text) {
    }

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int maxRetries;
    private final String siteUrl;
    private final String appTitle;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final LongConsumer sleeper;

    @Autowired
    public OpenRouterClient(
            ObjectMapper objectMapper,
            @Value("${openrouter.api.key:}") String apiKey,
            @Value("${openrouter.model:" + DEFAULT_MODEL + "}") String model,
            @Value("${openrouter.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl,
            @Value("${openrouter.timeout-seconds:45}") int timeoutSeconds,
            @Value("${openrouter.max-retries:2}") int maxRetries,
            @Value("${openrouter.site-url:}") String siteUrl,
            @Value("${openrouter.app-title:Bhidu AI Interviewer}") String appTitle) {
        this(
                objectMapper,
                apiKey,
                model,
                baseUrl,
                Duration.ofSeconds(Math.max(1, timeoutSeconds)),
                Math.max(0, maxRetries),
                siteUrl,
                appTitle,
                OpenRouterClient::sleepQuietly);
    }

    OpenRouterClient(
            ObjectMapper objectMapper,
            String apiKey,
            String model,
            String baseUrl,
            Duration timeout,
            int maxRetries,
            LongConsumer sleeper) {
        this(objectMapper, apiKey, model, baseUrl, timeout, maxRetries, "", "Bhidu AI Interviewer", sleeper);
    }

    OpenRouterClient(
            ObjectMapper objectMapper,
            String apiKey,
            String model,
            String baseUrl,
            Duration timeout,
            int maxRetries,
            String siteUrl,
            String appTitle,
            LongConsumer sleeper) {
        this.objectMapper = objectMapper;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? DEFAULT_MODEL : model.trim();
        this.baseUrl = stripTrailingSlash(baseUrl);
        this.maxRetries = Math.max(0, maxRetries);
        this.siteUrl = siteUrl == null ? "" : siteUrl.trim();
        this.appTitle = (appTitle == null || appTitle.isBlank()) ? "Bhidu AI Interviewer" : appTitle.trim();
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
        Map<String, Object> body = buildRequestBody(systemInstruction, messages, false, false);
        return executeWithRetries(body, false, false);
    }

    public JsonNode generateJson(String systemInstruction, List<Message> messages, Map<String, Object> responseSchema) {
        String enrichedSystem = appendSchemaInstruction(systemInstruction, responseSchema);

        int attempts = maxRetries + 1;
        boolean useResponseFormat = true;
        boolean disableReasoning = true;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            String raw = null;
            for (int fallback = 0; fallback < 3; fallback++) {
                Map<String, Object> reqBody = buildRequestBody(enrichedSystem, messages, useResponseFormat, disableReasoning);
                try {
                    raw = executeWithRetries(reqBody, useResponseFormat, disableReasoning);
                    break;
                } catch (ResponseFormatRejectedException ex) {
                    log.warn("Model '{}' rejected response_format=json_object; retrying without it.", model);
                    useResponseFormat = false;
                } catch (ReasoningOptionRejectedException ex) {
                    log.warn("Model '{}' rejected reasoning.enabled=false; retrying without it.", model);
                    disableReasoning = false;
                }
            }
            if (raw == null) {
                throw new AiException(502, "UPSTREAM_ERROR", "OpenRouter rejected the request options for model '" + model + "'.");
            }

            String cleaned = extractJsonObject(stripCodeFences(raw));
            try {
                JsonNode parsed = objectMapper.readTree(cleaned);
                if (hasRequiredFields(parsed, responseSchema)) {
                    return parsed;
                }
                log.warn("OpenRouter model '{}' returned JSON missing required fields on attempt {}/{}", model, attempt, attempts);
            } catch (JsonProcessingException ex) {
                log.warn("OpenRouter model '{}' returned invalid JSON on attempt {}/{}", model, attempt, attempts);
            }
            if (attempt == attempts) {
                throw new AiException(
                        502,
                        "INVALID_JSON",
                        "OpenRouter model '" + model + "' returned invalid or incomplete JSON. Please try again or switch OPENROUTER_MODEL.");
            }
        }
        throw new AiException(
                502,
                "INVALID_JSON",
                "OpenRouter model '" + model + "' returned invalid JSON. Please try again or switch OPENROUTER_MODEL.");
    }

    private String appendSchemaInstruction(String systemInstruction, Map<String, Object> responseSchema) {
        String base = systemInstruction == null ? "" : systemInstruction.trim();
        if (responseSchema == null || responseSchema.isEmpty()) {
            return base + "\n\nRespond with a valid JSON object only (no markdown fences, no commentary).";
        }
        try {
            String schemaJson = objectMapper.writeValueAsString(responseSchema);
            return base + "\n\nRespond with a single valid JSON object ONLY (no markdown fences, no extra prose) matching this exact schema:\n" + schemaJson;
        } catch (JsonProcessingException ex) {
            return base + "\n\nRespond with a valid JSON object only (no markdown fences, no commentary).";
        }
    }

    private Map<String, Object> buildRequestBody(
            String systemInstruction,
            List<Message> messages,
            boolean jsonObjectMode,
            boolean disableReasoning) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);

        List<Map<String, String>> apiMessages = new ArrayList<>();
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            apiMessages.add(Map.of("role", "system", "content", systemInstruction));
        }
        for (Message msg : messages) {
            String role = ("assistant".equals(msg.role()) || "model".equals(msg.role())) ? "assistant" : "user";
            apiMessages.add(Map.of("role", role, "content", msg.text() == null ? "" : msg.text()));
        }
        body.put("messages", apiMessages);

        if (jsonObjectMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        if (disableReasoning) {
            // Avoids free reasoning models spending 30-60s emitting hidden reasoning tokens on structured JSON turns.
            body.put("reasoning", Map.of("enabled", false));
        }
        return body;
    }

    private String executeWithRetries(
            Map<String, Object> body,
            boolean allowResponseFormatFallback,
            boolean allowReasoningFallback) {
        if (!isConfigured()) {
            throw new AiException(503, "MISSING_API_KEY", "OPENROUTER_API_KEY is not configured on the server.");
        }

        String endpoint = baseUrl + "/chat/completions";
        int attempts = maxRetries + 1;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                RestClient.RequestBodySpec spec = restClient.post()
                        .uri(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + apiKey);
                if (!siteUrl.isEmpty()) {
                    spec = spec.header("HTTP-Referer", siteUrl);
                }
                if (!appTitle.isEmpty()) {
                    spec = spec.header("X-Title", appTitle);
                }

                String responseBody = spec.body(body)
                        .retrieve()
                        .body(String.class);
                return extractText(responseBody);
            } catch (RestClientResponseException ex) {
                int status = ex.getStatusCode().value();
                String rawError = ex.getResponseBodyAsString();
                if (allowResponseFormatFallback && status == 400 && mentionsResponseFormat(rawError)) {
                    throw new ResponseFormatRejectedException();
                }
                if (allowReasoningFallback && status == 400 && mentionsReasoningOption(rawError)) {
                    throw new ReasoningOptionRejectedException();
                }
                if (status == 429) {
                    if (isDailyLimitError(rawError)) {
                        throw new AiException(
                                429,
                                "DAILY_LIMIT_REACHED",
                                "OpenRouter free daily request limit reached (HTTP 429). Wait for the daily reset, switch OPENROUTER_MODEL, or add credits.",
                                ex);
                    }
                    if (attempt < attempts) {
                        long waitMs = retryDelayMs(ex, attempt);
                        log.warn("OpenRouter rate limited (HTTP 429); retrying attempt {}/{} in {} ms", attempt + 1, attempts, waitMs);
                        sleeper.accept(waitMs);
                        continue;
                    }
                    throw new AiException(
                            429,
                            "RATE_LIMITED",
                            "OpenRouter rate limit reached (HTTP 429). Please wait a moment and try again.",
                            ex);
                }
                if (status >= 500 && status < 600 && attempt < attempts) {
                    long waitMs = retryDelayMs(ex, attempt);
                    log.warn("OpenRouter server error (HTTP {}); retrying attempt {}/{} in {} ms", status, attempt + 1, attempts, waitMs);
                    sleeper.accept(waitMs);
                    continue;
                }
                throw mapHttpError(status, ex);
            } catch (ResourceAccessException ex) {
                if (hasTimeoutCause(ex)) {
                    if (attempt < attempts) {
                        log.warn("OpenRouter request timed out; retrying attempt {}/{}", attempt + 1, attempts);
                        continue;
                    }
                    throw new AiException(
                            504,
                            "TIMEOUT",
                            "OpenRouter took too long to respond (timeout). Please try again.",
                            ex);
                }
                throw new AiException(
                        502,
                        "UPSTREAM_ERROR",
                        "Could not reach OpenRouter API. Please check the server connection.",
                        ex);
            } catch (RestClientException ex) {
                // Covers mid-body IOException: closed / dropped streams from JDK HttpClient during slow responses.
                if (hasTimeoutCause(ex)) {
                    if (attempt < attempts) {
                        log.warn("OpenRouter response timed out while reading body; retrying attempt {}/{}", attempt + 1, attempts);
                        continue;
                    }
                    throw new AiException(
                            504,
                            "TIMEOUT",
                            "OpenRouter took too long to respond (timeout). Please try again.",
                            ex);
                }
                if (attempt < attempts) {
                    log.warn("OpenRouter connection dropped while reading response ({}); retrying attempt {}/{}", ex.getMessage(), attempt + 1, attempts);
                    sleeper.accept(500L);
                    continue;
                }
                throw new AiException(
                        502,
                        "UPSTREAM_ERROR",
                        "OpenRouter connection closed before completing the response. Please try again.",
                        ex);
            }
        }

        throw new AiException(502, "UPSTREAM_ERROR", "OpenRouter request failed after retries.");
    }

    private String extractText(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new AiException(502, "EMPTY_RESPONSE", "OpenRouter returned an empty response.");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(responseBody);
        } catch (JsonProcessingException ex) {
            throw new AiException(502, "INVALID_JSON", "OpenRouter returned an unreadable response payload.", ex);
        }

        // OpenRouter occasionally returns HTTP 200 with an error object on provider failures.
        JsonNode errNode = root.path("error");
        if (!errNode.isMissingNode() && errNode.isObject()) {
            int code = errNode.path("code").asInt(502);
            String msg = errNode.path("message").asText("Provider error").trim();
            if (code == 429 && isDailyLimitError(msg)) {
                throw new AiException(429, "DAILY_LIMIT_REACHED",
                        "OpenRouter free daily request limit reached (HTTP 429). Wait for the daily reset, switch OPENROUTER_MODEL, or add credits.");
            }
            if (code == 429) {
                throw new AiException(429, "RATE_LIMITED",
                        "OpenRouter rate limit reached (HTTP 429). Please wait a moment and try again.");
            }
            if (code == 402) {
                throw new AiException(402, "INSUFFICIENT_CREDITS",
                        "OpenRouter credits are insufficient (HTTP 402). Add credits or switch OPENROUTER_MODEL to a free model.");
            }
            throw new AiException(502, "UPSTREAM_ERROR", "OpenRouter provider error: " + msg);
        }

        JsonNode message = root.path("choices").path(0).path("message");
        JsonNode content = message.get("content");
        StringBuilder sb = new StringBuilder();
        if (content != null && content.isTextual()) {
            sb.append(content.asText());
        } else if (content != null && content.isArray()) {
            for (JsonNode part : content) {
                String type = part.path("type").asText("text");
                if ("text".equals(type) && part.path("text").isTextual()) {
                    sb.append(part.path("text").asText());
                }
            }
        }

        String text = sb.toString().trim();
        if (text.isEmpty()) {
            String reason = root.path("choices").path(0).path("finish_reason").asText("Empty response");
            throw new AiException(502, "EMPTY_RESPONSE", "No response from OpenRouter (" + reason + ").");
        }
        return text;
    }

    private AiException mapHttpError(int status, RestClientResponseException ex) {
        String upstreamDetail = extractErrorMessage(ex.getResponseBodyAsString());
        String lowerDetail = upstreamDetail.toLowerCase(Locale.ROOT);
        if (status == 401 || status == 403 || (status == 400 && (lowerDetail.contains("api key") || lowerDetail.contains("auth")))) {
            return new AiException(
                    502,
                    "INVALID_API_KEY",
                    "OpenRouter API key was rejected (HTTP " + status + "). Please check OPENROUTER_API_KEY on the server.",
                    ex);
        }
        if (status == 402) {
            return new AiException(
                    402,
                    "INSUFFICIENT_CREDITS",
                    "OpenRouter credits are insufficient (HTTP 402). Add credits or switch OPENROUTER_MODEL to a free model.",
                    ex);
        }
        if (status == 404) {
            return new AiException(
                    502,
                    "MODEL_NOT_FOUND",
                    "OpenRouter model '" + model + "' was not found or is unavailable (HTTP 404). Please check OPENROUTER_MODEL.",
                    ex);
        }
        String suffix = upstreamDetail.isEmpty() ? "" : ": " + upstreamDetail;
        return new AiException(502, "UPSTREAM_ERROR", "OpenRouter API error (HTTP " + status + ")" + suffix, ex);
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

    private static boolean mentionsResponseFormat(String raw) {
        if (raw == null) {
            return false;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        return lower.contains("response_format") || lower.contains("json_object") || lower.contains("structured output");
    }

    private static boolean mentionsReasoningOption(String raw) {
        if (raw == null) {
            return false;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        return lower.contains("reasoning");
    }

    private static boolean isDailyLimitError(String raw) {
        if (raw == null) {
            return false;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        return lower.contains("free-models-per-day")
                || lower.contains("daily limit")
                || lower.contains("per-day")
                || lower.contains("per day");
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

    private static String extractJsonObject(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed;
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private static String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return DEFAULT_BASE_URL;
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

    private static boolean hasRequiredFields(JsonNode parsed, Map<String, Object> responseSchema) {
        if (parsed == null || !parsed.isObject()) {
            return false;
        }
        if (responseSchema == null || !(responseSchema.get("required") instanceof List<?> requiredList)) {
            return true;
        }
        for (Object req : requiredList) {
            if (req instanceof String key && (!parsed.has(key) || parsed.get(key).isNull())) {
                return false;
            }
        }
        return true;
    }

    private static class ResponseFormatRejectedException extends RuntimeException {
    }

    private static class ReasoningOptionRejectedException extends RuntimeException {
    }
}
