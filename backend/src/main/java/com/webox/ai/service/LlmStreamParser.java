package com.webox.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class LlmStreamParser {
    private final ObjectMapper objectMapper;

    public LlmStreamParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public boolean isDone(String line) {
        if (line == null) {
            return false;
        }
        String trimmed = line.trim();
        return "data: [DONE]".equals(trimmed) || "data:[DONE]".equals(trimmed);
    }

    public String extractContent(String line) {
        if (line == null) {
            return null;
        }
        String trimmed = line.trim();
        if (!trimmed.startsWith("data:")) {
            return null;
        }
        String payload = trimmed.substring(5).trim();
        if (payload.isEmpty() || "[DONE]".equals(payload)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode content = root.path("choices").path(0).path("delta").path("content");
            if (content.isTextual()) {
                return content.asText();
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
