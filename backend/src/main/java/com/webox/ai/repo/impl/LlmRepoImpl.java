package com.webox.ai.repo.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.ai.model.LlmMessage;
import com.webox.ai.repo.LlmException;
import com.webox.ai.repo.LlmRepo;
import com.webox.ai.service.LlmStreamParser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Repository
public class LlmRepoImpl implements LlmRepo {
    private final String baseUrl;
    private final String model;
    private final String apiKey;
    private final long timeoutSeconds;
    private final ObjectMapper objectMapper;
    private final LlmStreamParser parser;
    private final HttpClient httpClient;

    public LlmRepoImpl(@Value("${webox.ai.base-url:https://api.deepseek.com/v1}") String baseUrl,
                       @Value("${webox.ai.model:deepseek-chat}") String model,
                       @Value("${webox.ai.api-key:}") String apiKey,
                       @Value("${webox.ai.timeout-seconds:60}") long timeoutSeconds,
                       ObjectMapper objectMapper) {
        this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://api.deepseek.com/v1" : baseUrl.trim();
        this.model = model == null || model.isBlank() ? "deepseek-chat" : model.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.timeoutSeconds = timeoutSeconds > 0 ? timeoutSeconds : 60;
        this.objectMapper = objectMapper;
        this.parser = new LlmStreamParser(objectMapper);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public void streamChat(List<LlmMessage> messages, Consumer<String> onDelta) {
        if (apiKey.isBlank()) {
            throw new LlmException("AI_NOT_CONFIGURED",
                    "AI assistant is not configured. Please set LLM_API_KEY and try again.");
        }
        try {
            String url = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            HttpRequest request = HttpRequest.newBuilder(URI.create(url + "/chat/completions"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(buildRequestBody(messages), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<InputStream> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) {
                    throw new LlmException("AI_UPSTREAM_ERROR",
                            "AI service returned an error. Please try again.");
                }
                BufferedReader reader = new BufferedReader(new InputStreamReader(body, StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (parser.isDone(line)) {
                        break;
                    }
                    String content = parser.extractContent(line);
                    if (content != null && !content.isEmpty()) {
                        onDelta.accept(content);
                    }
                }
            }
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("AI_UPSTREAM_ERROR", "AI request was interrupted. Please try again.");
        } catch (IOException | RuntimeException e) {
            throw new LlmException("AI_UPSTREAM_ERROR",
                    "AI service is temporarily unavailable. Please try again.");
        }
    }

    private String buildRequestBody(List<LlmMessage> messages) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("stream", true);
        body.put("temperature", 0.4);
        List<Map<String, String>> messagePayloads = messages.stream()
                .map(m -> Map.of("role", m.role(), "content", m.content()))
                .toList();
        body.put("messages", messagePayloads);
        return objectMapper.writeValueAsString(body);
    }
}
