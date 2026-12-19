package com.webox.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.ai.model.AiDoneEvent;
import com.webox.ai.model.AiErrorEvent;
import com.webox.ai.model.AiRecommendationDTO;
import com.webox.ai.model.LlmMessage;
import com.webox.ai.repo.LlmException;
import com.webox.ai.repo.LlmRepo;
import com.webox.ai.service.AiRecommendationService;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.menu.model.MenuItemDTO;
import com.webox.menu.model.MenuResponse;
import com.webox.menu.service.MenuService;
import com.webox.order.repo.OrderRepo;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.service.PreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiRecommendationServiceTest {
    private MenuService menuService;
    private PreferenceService preferenceService;
    private OrderRepo orderRepo;
    private LlmRepo llmRepo;
    private AiRecommendationService service;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-19T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final LocalDate today = LocalDate.of(2026, 12, 19);

    @BeforeEach
    void setUp() {
        menuService = mock(MenuService.class);
        preferenceService = mock(PreferenceService.class);
        orderRepo = mock(OrderRepo.class);
        llmRepo = mock(LlmRepo.class);
        service = new AiRecommendationService(menuService, preferenceService, orderRepo, llmRepo,
                new ObjectMapper(), clock, Runnable::run, "test-api-key");
    }

    private MenuItemDTO item(long id, String name, String price, List<String> allergens, int remaining, boolean soldOut) {
        return new MenuItemDTO(id, name, "Description", price, "Chinese", "Chicken", "None", allergens,
                "/img.jpg", remaining, soldOut, remaining > 0 && remaining <= 3, List.of(), null, null);
    }

    private List<Map.Entry<String, Object>> collect(BiConsumer<String, Object> sink) {
        List<Map.Entry<String, Object>> events = new ArrayList<>();
        sink = (name, payload) -> events.add(new AbstractMap.SimpleEntry<>(name, payload));
        return events;
    }

    @Test
    void filterCandidatesEnforcesStockAllergensAndHistory() {
        PreferenceDTO pref = new PreferenceDTO(List.of("Egg"), List.of("Chinese"), "Medium", "Medium",
                "15.00", "40.00", true);
        List<MenuItemDTO> items = List.of(
                item(1, "Eligible", "22.00", List.of("Peanuts"), 5, false),
                item(2, "Sold Out", "22.00", List.of(), 0, true),
                item(3, "Has Egg", "22.00", List.of("egg"), 5, false),
                item(4, "Recent", "22.00", List.of(), 5, false),
                item(5, "Zero Stock", "22.00", List.of(), 0, false));

        List<MenuItemDTO> filtered = service.filterCandidates(items, pref, Set.of(4L));

        assertEquals(1, filtered.size());
        assertEquals(1L, filtered.get(0).id());
    }

    @Test
    void noEligibleDishesSendsErrorWithoutCallingLlm() {
        when(menuService.getDailyMenu(eq(today), isNull(), isNull(), eq(false), eq(7L)))
                .thenReturn(new MenuResponse(today, List.of(item(2, "Sold Out", "22.00", List.of(), 0, true))));
        when(preferenceService.get(7L)).thenReturn(PreferenceDTO.empty());
        when(orderRepo.listRecentOrderedDishIds(eq(7L), any(LocalDateTime.class))).thenReturn(List.of());
        List<Map.Entry<String, Object>> events = new ArrayList<>();

        service.streamRecommendations(7L, "Something light", (n, p) -> events.add(new AbstractMap.SimpleEntry<>(n, p)));

        assertEquals(1, events.size());
        assertEquals("error", events.get(0).getKey());
        assertEquals("NO_AVAILABLE_DISHES", ((AiErrorEvent) events.get(0).getValue()).code());
        verify(llmRepo, never()).streamChat(anyList(), any());
    }

    @Test
    void missingApiKeySendsConfiguredError() {
        AiRecommendationService noKeyService = new AiRecommendationService(menuService, preferenceService, orderRepo,
                llmRepo, new ObjectMapper(), clock, Runnable::run, "");
        when(menuService.getDailyMenu(eq(today), isNull(), isNull(), eq(false), eq(7L)))
                .thenReturn(new MenuResponse(today, List.of(item(1, "Kung Pao Chicken", "22.00", List.of(), 5, false))));
        when(preferenceService.get(7L)).thenReturn(PreferenceDTO.empty());
        when(orderRepo.listRecentOrderedDishIds(eq(7L), any(LocalDateTime.class))).thenReturn(List.of());
        List<Map.Entry<String, Object>> events = new ArrayList<>();

        noKeyService.streamRecommendations(7L, "Something light",
                (n, p) -> events.add(new AbstractMap.SimpleEntry<>(n, p)));

        assertEquals(1, events.size());
        assertEquals("error", events.get(0).getKey());
        AiErrorEvent error = (AiErrorEvent) events.get(0).getValue();
        assertEquals("AI_NOT_CONFIGURED", error.code());
        assertTrue(error.message().contains("not configured"));
        verify(llmRepo, never()).streamChat(anyList(), any());
    }

    @Test
    void streamsRecommendationsFromSplitChunksAndRejectsInvalidAndHallucinatedLines() {
        MenuItemDTO first = item(1, "Kung Pao Chicken", "22.00", List.of("Peanuts"), 5, false);
        MenuItemDTO second = item(2, "Caesar Salad", "28.50", List.of("Dairy"), 2, false);
        when(menuService.getDailyMenu(eq(today), isNull(), isNull(), eq(false), eq(7L)))
                .thenReturn(new MenuResponse(today, List.of(first, second)));
        when(preferenceService.get(7L)).thenReturn(new PreferenceDTO(List.of(), List.of("Japanese"),
                "Medium", "Medium", "15.00", "40.00", true));
        when(orderRepo.listRecentOrderedDishIds(eq(7L), any(LocalDateTime.class))).thenReturn(List.of());
        doAnswer(inv -> {
            @SuppressWarnings("unchecked")
            java.util.function.Consumer<String> onDelta = inv.getArgument(1);
            onDelta.accept("{\"dishId\":1,\"reason\":\"High ");
            onDelta.accept("protein and light\"}\n```json\n{\"dishId\":99,\"reason\":\"Hallucinated\"}\n"
                    + "not json at all\n{\"dishId\":2,\"reason\":\"Fresh and light\"}\n"
                    + "{\"dishId\":2,\"reason\":\"Duplicate\"}\n{\"dishId\":2,\"reason\":\"Flush line\"}");
            return null;
        }).when(llmRepo).streamChat(anyList(), any());

        List<Map.Entry<String, Object>> events = new ArrayList<>();
        service.streamRecommendations(7L, "I want something light today",
                (n, p) -> events.add(new AbstractMap.SimpleEntry<>(n, p)));

        List<AiRecommendationDTO> cards = events.stream()
                .filter(e -> "recommendation".equals(e.getKey()))
                .map(e -> (AiRecommendationDTO) e.getValue())
                .toList();
        assertEquals(2, cards.size());
        assertEquals(1L, cards.get(0).dishId());
        assertEquals("High protein and light", cards.get(0).reason());
        assertEquals("22.00", cards.get(0).price());
        assertFalse(cards.get(0).lowStock());
        assertEquals(2L, cards.get(1).dishId());
        assertEquals("Fresh and light", cards.get(1).reason());
        assertTrue(cards.get(1).lowStock());
        assertEquals("done", events.get(events.size() - 1).getKey());
        assertEquals(2, ((AiDoneEvent) events.get(events.size() - 1).getValue()).count());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LlmMessage>> messagesCaptor = ArgumentCaptor.forClass(List.class);
        verify(llmRepo).streamChat(messagesCaptor.capture(), any());
        List<LlmMessage> messages = messagesCaptor.getValue();
        assertEquals(2, messages.size());
        assertTrue(messages.get(1).content().contains("I want something light today"));
        assertTrue(messages.get(1).content().contains("Kung Pao Chicken"));
        assertTrue(messages.get(1).content().contains("Japanese"));
    }

    @Test
    void upstreamFailureSendsErrorEvent() {
        when(menuService.getDailyMenu(eq(today), isNull(), isNull(), eq(false), eq(7L)))
                .thenReturn(new MenuResponse(today, List.of(item(1, "Kung Pao Chicken", "22.00", List.of(), 5, false))));
        when(preferenceService.get(7L)).thenReturn(PreferenceDTO.empty());
        when(orderRepo.listRecentOrderedDishIds(eq(7L), any(LocalDateTime.class))).thenReturn(List.of());
        doThrow(new LlmException("AI_UPSTREAM_ERROR", "AI service returned an error. Please try again."))
                .when(llmRepo).streamChat(anyList(), any());
        List<Map.Entry<String, Object>> events = new ArrayList<>();

        service.streamRecommendations(7L, "Lunch please", (n, p) -> events.add(new AbstractMap.SimpleEntry<>(n, p)));

        assertEquals(1, events.size());
        assertEquals("error", events.get(0).getKey());
        AiErrorEvent error = (AiErrorEvent) events.get(0).getValue();
        assertEquals("AI_UPSTREAM_ERROR", error.code());
        assertFalse(error.message().isBlank());
    }

    @Test
    void validationRejectsBlankAndTooLongQueries() {
        BusinessException blank = assertThrows(BusinessException.class, () -> service.recommend(7L, "   "));
        assertEquals(ErrorCode.VALIDATION_ERROR, blank.getErrorCode());
        assertTrue(blank.getMessage().contains("enter"));

        BusinessException tooLong = assertThrows(BusinessException.class,
                () -> service.recommend(7L, "a".repeat(501)));
        assertEquals(ErrorCode.VALIDATION_ERROR, tooLong.getErrorCode());
        assertTrue(tooLong.getMessage().contains("500"));
    }
}
