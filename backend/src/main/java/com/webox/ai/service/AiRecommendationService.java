package com.webox.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.ai.model.AiDoneEvent;
import com.webox.ai.model.AiErrorEvent;
import com.webox.ai.model.AiRecommendationDTO;
import com.webox.ai.model.LlmMessage;
import com.webox.ai.repo.LlmException;
import com.webox.ai.repo.LlmRepo;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.menu.model.MenuItemDTO;
import com.webox.menu.model.MenuResponse;
import com.webox.menu.service.MenuService;
import com.webox.order.repo.OrderRepo;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.service.PreferenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;

@Service
public class AiRecommendationService {
    private static final Logger log = LoggerFactory.getLogger(AiRecommendationService.class);
    private static final int MAX_QUERY_LENGTH = 500;
    private static final long STREAM_TIMEOUT_MILLIS = 60_000L;
    private static final String SYSTEM_PROMPT =
            "You are WeBox's meal recommendation assistant for employees.\n" +
            "Recommend dishes ONLY from the provided eligible candidate list. Never invent or recommend a dish outside the list.\n" +
            "Return ONLY newline-delimited JSON (NDJSON), one JSON object per line, with no markdown fences and no extra text.\n" +
            "Return 1 to 4 lines total. Each line MUST be exactly: {\"dishId\": <number>, \"reason\": \"<English reason, max 25 words>\"}\n" +
            "Each reason must be personalized to the employee's request and dietary preferences and written in English.";

    private final MenuService menuService;
    private final PreferenceService preferenceService;
    private final OrderRepo orderRepo;
    private final LlmRepo llmRepo;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Executor aiExecutor;
    private final String apiKey;

    public AiRecommendationService(MenuService menuService, PreferenceService preferenceService, OrderRepo orderRepo,
                                   LlmRepo llmRepo, ObjectMapper objectMapper, Clock clock, Executor aiExecutor,
                                   @Value("${webox.ai.api-key:}") String apiKey) {
        this.menuService = menuService;
        this.preferenceService = preferenceService;
        this.orderRepo = orderRepo;
        this.llmRepo = llmRepo;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.aiExecutor = aiExecutor;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public void validateQuery(String query) {
        if (query == null || query.trim().isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "Please enter what you would like to eat.");
        }
        if (query.trim().length() > MAX_QUERY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "Request must be at most 500 characters.");
        }
    }

    public List<MenuItemDTO> filterCandidates(List<MenuItemDTO> items, PreferenceDTO pref, Set<Long> recentDishIds) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<String> flaggedAllergens = pref == null || pref.allergens() == null ? List.of() : pref.allergens();
        Set<Long> recent = recentDishIds == null ? Set.of() : recentDishIds;
        List<MenuItemDTO> result = new ArrayList<>();
        for (MenuItemDTO item : items) {
            if (item == null || item.id() == null) {
                continue;
            }
            if (item.soldOut() || item.remainingStock() == null || item.remainingStock() <= 0) {
                continue;
            }
            if (recent.contains(item.id())) {
                continue;
            }
            boolean hasFlaggedAllergen = item.allergens() != null && item.allergens().stream()
                    .filter(a -> a != null)
                    .anyMatch(a -> flaggedAllergens.stream()
                            .filter(f -> f != null)
                            .anyMatch(f -> f.trim().equalsIgnoreCase(a.trim())));
            if (hasFlaggedAllergen) {
                continue;
            }
            result.add(item);
        }
        return result;
    }

    public String buildUserPrompt(String query, PreferenceDTO pref, List<MenuItemDTO> candidates) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("allergens", pref == null || pref.allergens() == null ? List.of() : pref.allergens());
        context.put("preferredCuisines", pref == null || pref.preferredCuisines() == null ? List.of() : pref.preferredCuisines());
        context.put("spicePreference", pref == null ? null : pref.spicePreference());
        context.put("flavorPreference", pref == null ? null : pref.flavorPreference());
        context.put("budgetMin", pref == null ? null : pref.budgetMin());
        context.put("budgetMax", pref == null ? null : pref.budgetMax());
        List<Map<String, Object>> candidatePayload = new ArrayList<>();
        for (MenuItemDTO item : candidates) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("dishId", item.id());
            c.put("name", item.name());
            c.put("description", item.description());
            c.put("price", item.price());
            c.put("category", item.category());
            c.put("protein", item.protein());
            c.put("spiceLevel", item.spiceLevel());
            c.put("allergens", item.allergens());
            c.put("remainingStock", item.remainingStock());
            candidatePayload.add(c);
        }
        try {
            return "Employee request: " + query.trim()
                    + "\nEmployee dietary preferences (JSON): " + objectMapper.writeValueAsString(context)
                    + "\nEligible candidate dishes (JSON): " + objectMapper.writeValueAsString(candidatePayload)
                    + "\nReturn 1 to 4 recommendations as NDJSON lines.";
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to prepare the AI request");
        }
    }

    public void streamRecommendations(Long userId, String query, BiConsumer<String, Object> sink) {
        validateQuery(query);
        LocalDate today = LocalDate.now(clock);
        MenuResponse menu = menuService.getDailyMenu(today, null, null, false, userId);
        List<MenuItemDTO> items = menu == null || menu.items() == null ? List.of() : menu.items();
        PreferenceDTO pref = preferenceService.get(userId);
        if (pref == null) {
            pref = PreferenceDTO.empty();
        }
        List<Long> recentIds = orderRepo.listRecentOrderedDishIds(userId, LocalDateTime.now(clock).minusDays(7));
        Set<Long> recent = recentIds == null ? Set.of() : new HashSet<>(recentIds);
        List<MenuItemDTO> candidates = filterCandidates(items, pref, recent);
        if (candidates.isEmpty()) {
            sink.accept("error", new AiErrorEvent("NO_AVAILABLE_DISHES",
                    "No available dishes match your preferences, allergens, and recent orders today."));
            return;
        }
        if (apiKey.isBlank()) {
            sink.accept("error", new AiErrorEvent("AI_NOT_CONFIGURED",
                    "AI assistant is not configured. Please set LLM_API_KEY and try again."));
            return;
        }
        Map<Long, MenuItemDTO> candidateById = new LinkedHashMap<>();
        for (MenuItemDTO candidate : candidates) {
            candidateById.put(candidate.id(), candidate);
        }
        String userPrompt = buildUserPrompt(query, pref, candidates);
        List<LlmMessage> messages = List.of(
                new LlmMessage("system", SYSTEM_PROMPT),
                new LlmMessage("user", userPrompt));
        NdjsonLineBuffer buffer = new NdjsonLineBuffer();
        Set<Long> emitted = new HashSet<>();
        int[] count = {0};
        try {
            llmRepo.streamChat(messages, delta -> {
                for (String line : buffer.feed(delta)) {
                    emitLine(line, candidateById, emitted, sink, count);
                }
            });
            for (String line : buffer.flush()) {
                emitLine(line, candidateById, emitted, sink, count);
            }
            sink.accept("done", new AiDoneEvent(count[0]));
        } catch (LlmException e) {
            sink.accept("error", new AiErrorEvent(e.getCode(), e.getMessage()));
        } catch (Exception e) {
            log.warn("AI recommendation stream failed: {}", e.getClass().getSimpleName());
            sink.accept("error", new AiErrorEvent("AI_UPSTREAM_ERROR",
                    "AI assistant is temporarily unavailable. Please try again."));
        }
    }

    public SseEmitter recommend(Long userId, String query) {
        validateQuery(query);
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MILLIS);
        aiExecutor.execute(() -> {
            try {
                streamRecommendations(userId, query, (name, payload) -> sendSerialized(emitter, name, payload));
            } finally {
                try {
                    emitter.complete();
                } catch (Exception ignored) {
                    // connection already closed
                }
            }
        });
        return emitter;
    }

    private void sendSerialized(SseEmitter emitter, String name, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().name(name).data(json));
        } catch (Exception ignored) {
            // client disconnected; keep stream cleanup best-effort
        }
    }

    private void emitLine(String line, Map<Long, MenuItemDTO> candidateById, Set<Long> emitted,
                          BiConsumer<String, Object> sink, int[] count) {
        if (line == null) {
            return;
        }
        String cleaned = line.trim();
        if (!cleaned.contains("{")) {
            return;
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(cleaned.substring(start, end + 1));
            Long dishId = parseDishId(node.get("dishId"));
            if (dishId == null || !candidateById.containsKey(dishId) || emitted.contains(dishId)) {
                return;
            }
            String reason = node.path("reason").isTextual() ? node.path("reason").asText() : "";
            reason = reason.replaceAll("\\s+", " ").trim();
            if (reason.isEmpty()) {
                reason = "Recommended for you";
            }
            if (reason.length() > 300) {
                reason = reason.substring(0, 300).trim();
            }
            MenuItemDTO c = candidateById.get(dishId);
            emitted.add(dishId);
            sink.accept("recommendation", new AiRecommendationDTO(
                    c.id(), c.name(), c.description(), c.price(), c.category(), c.protein(), c.spiceLevel(),
                    c.allergens(), c.imageUrl(), c.remainingStock(), c.lowStock(), c.soldOut(),
                    c.optionGroups(), reason));
            count[0]++;
        } catch (Exception ignored) {
            // ignore malformed or non-JSON lines produced by the model
        }
    }

    private Long parseDishId(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.asLong();
        }
        if (node.isTextual()) {
            try {
                return Long.parseLong(node.asText().trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
