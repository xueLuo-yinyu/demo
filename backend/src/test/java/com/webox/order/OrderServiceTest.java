package com.webox.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.common.exception.InsufficientStockException;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import com.webox.menu.repo.MenuRepo;
import com.webox.menu.service.MenuCache;
import com.webox.menu.service.StockEventPublisher;
import com.webox.order.model.CreateOrderRequest;
import com.webox.order.model.OrderBO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.OrderItemRequest;
import com.webox.order.model.StockShortageDTO;
import com.webox.order.repo.OrderRepo;
import com.webox.order.service.CutoffPolicy;
import com.webox.order.service.OrderService;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.service.PreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderServiceTest {
    private OrderRepo orderRepo;
    private MenuRepo menuRepo;
    private PreferenceService preferenceService;
    private MenuCache menuCache;
    private StockEventPublisher stockEventPublisher;
    private OrderService orderService;
    private final LocalDate today = LocalDate.of(2026, 12, 19);

    private static final Clock MORNING_CLOCK = Clock.fixed(
            LocalDateTime.of(2026, 12, 19, 9, 0).atZone(ZoneId.of("Asia/Shanghai")).toInstant(),
            ZoneId.of("Asia/Shanghai"));

    private void init(Clock clock) {
        orderRepo = mock(OrderRepo.class);
        menuRepo = mock(MenuRepo.class);
        preferenceService = mock(PreferenceService.class);
        menuCache = mock(MenuCache.class);
        stockEventPublisher = mock(StockEventPublisher.class);
        orderService = new OrderService(orderRepo, menuRepo, preferenceService, menuCache,
                stockEventPublisher, new CutoffPolicy(), clock, new ObjectMapper());
        when(orderRepo.insertOrder(any(OrderDO.class))).thenAnswer(inv -> {
            OrderDO o = inv.getArgument(0);
            o.setId(100L);
            return o;
        });
    }

    @BeforeEach
    void setUp() {
        init(MORNING_CLOCK);
    }

    private DishDO dish(long id, String name, String price) {
        DishDO d = new DishDO();
        d.setId(id);
        d.setName(name);
        d.setPrice(new BigDecimal(price));
        d.setCategory("Chinese");
        d.setProtein("Chicken");
        d.setSpiceLevel("Medium");
        d.setImageUrl("/img.jpg");
        d.setOnShelf(true);
        return d;
    }

    private DailyMenuRowDO menuRow(long dishId, int remaining) {
        DailyMenuRowDO row = new DailyMenuRowDO();
        row.setId(dishId);
        row.setDishId(dishId);
        row.setMenuDate(today);
        row.setRemainingStock(remaining);
        row.setTotalStock(remaining);
        return row;
    }

    private CreateOrderRequest request(String key, String meal, List<OrderItemRequest> items) {
        return new CreateOrderRequest(key, today, meal, "Building A, Floor 3", items);
    }

    private void stubStockLock(DailyMenuRowDO... rows) {
        List<DailyMenuRowDO> sorted = java.util.Arrays.stream(rows)
                .sorted(java.util.Comparator.comparing(DailyMenuRowDO::getDishId))
                .toList();
        List<Long> ids = sorted.stream().map(DailyMenuRowDO::getDishId).toList();
        when(menuRepo.lockDailyMenuRows(eq(today), eq(ids))).thenReturn(sorted);
    }

    private void stubBasicDish(long dishId) {
        when(menuRepo.findDishById(dishId)).thenReturn(dish(dishId, "Kung Pao Chicken", "22.00"));
        when(menuRepo.findDailyMenuRow(today, dishId)).thenReturn(menuRow(dishId, 50));
        stubStockLock(menuRow(dishId, 50));
        when(menuRepo.deductStock(eq(today), eq(dishId), anyInt())).thenReturn(true);
        when(menuRepo.listGroupsByDishId(dishId)).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(dishId)).thenReturn(List.of());
    }

    @Test
    void createOrderComputesServerSideTotalAndPersists() {
        stubBasicDish(1L);
        OrderBO result = orderService.createOrder(7L, request("key-1", "Lunch",
                List.of(new OrderItemRequest(1L, List.of(), 2))));

        assertEquals("44.00", result.totalAmount());
        assertEquals("Pending", result.status());
        assertEquals(today, result.deliveryDate());
        assertEquals("Lunch", result.mealPeriod());

        ArgumentCaptor<OrderDO> orderCaptor = ArgumentCaptor.forClass(OrderDO.class);
        verify(orderRepo).insertOrder(orderCaptor.capture());
        assertEquals(new BigDecimal("44.00"), orderCaptor.getValue().getTotalAmount());
        ArgumentCaptor<OrderItemDO> itemCaptor = ArgumentCaptor.forClass(OrderItemDO.class);
        verify(orderRepo).insertItem(itemCaptor.capture());
        assertEquals(new BigDecimal("44.00"), itemCaptor.getValue().getSubtotal());
        assertEquals(new BigDecimal("22.00"), itemCaptor.getValue().getUnitPrice());
        verify(menuRepo).deductStock(today, 1L, 2);
        verify(orderRepo).saveAddressIfAbsent(eq(7L), eq("Building A, Floor 3"), any());
        verify(menuCache).evictAll();
    }

    @Test
    void createOrderIncludesOptionSurchargeInPrice() {
        DishDO burger = dish(9L, "Classic Beef Burger", "38.00");
        when(menuRepo.findDishById(9L)).thenReturn(burger);
        when(menuRepo.findDailyMenuRow(today, 9L)).thenReturn(menuRow(9L, 50));
        stubStockLock(menuRow(9L, 50));
        when(menuRepo.deductStock(today, 9L, 1)).thenReturn(true);

        DishOptionGroupDO bun = new DishOptionGroupDO();
        bun.setId(6L);
        bun.setDishId(9L);
        bun.setName("Bun");
        bun.setRequired(true);
        DishOptionGroupDO addons = new DishOptionGroupDO();
        addons.setId(8L);
        addons.setDishId(9L);
        addons.setName("Add-ons");
        addons.setRequired(false);
        when(menuRepo.listGroupsByDishId(9L)).thenReturn(List.of(bun, addons));

        DishOptionDO plain = new DishOptionDO();
        plain.setId(15L);
        plain.setGroupId(6L);
        plain.setName("Plain");
        plain.setPriceDelta(new BigDecimal("0.00"));
        DishOptionDO cheese = new DishOptionDO();
        cheese.setId(21L);
        cheese.setGroupId(8L);
        cheese.setName("Cheese");
        cheese.setPriceDelta(new BigDecimal("3.00"));
        when(menuRepo.listOptionsByDishId(9L)).thenReturn(List.of(plain, cheese));

        OrderBO result = orderService.createOrder(7L, request("key-opt", "Lunch",
                List.of(new OrderItemRequest(9L, List.of(15L, 21L), 0 + 1))));

        assertEquals("41.00", result.totalAmount());
        assertEquals("41.00", result.items().get(0).unitPrice());
        assertEquals("3.00", result.items().get(0).optionsPrice());
        assertEquals(2, result.items().get(0).options().size());
    }

    @Test
    void createOrderRejectsMoreThanFivePortions() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.createOrder(7L, request("key-2", "Lunch", List.of(
                        new OrderItemRequest(1L, List.of(), 3),
                        new OrderItemRequest(2L, List.of(), 3)))));
        assertEquals(ErrorCode.ORDER_QUANTITY_LIMIT, e.getErrorCode());
        verify(menuRepo, never()).deductStock(any(), anyLong(), anyInt());
        verify(orderRepo, never()).insertOrder(any());
    }

    @Test
    void createOrderRejectsMissingRequiredOption() {
        DishDO burger = dish(9L, "Classic Beef Burger", "38.00");
        when(menuRepo.findDishById(9L)).thenReturn(burger);
        when(menuRepo.findDailyMenuRow(today, 9L)).thenReturn(menuRow(9L, 50));
        DishOptionGroupDO bun = new DishOptionGroupDO();
        bun.setId(6L);
        bun.setDishId(9L);
        bun.setName("Bun");
        bun.setRequired(true);
        when(menuRepo.listGroupsByDishId(9L)).thenReturn(List.of(bun));
        DishOptionDO plain = new DishOptionDO();
        plain.setId(15L);
        plain.setGroupId(6L);
        plain.setName("Plain");
        plain.setPriceDelta(BigDecimal.ZERO);
        when(menuRepo.listOptionsByDishId(9L)).thenReturn(List.of(plain));

        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.createOrder(7L, request("key-req", "Lunch",
                        List.of(new OrderItemRequest(9L, List.of(), 1)))));
        assertEquals(ErrorCode.VALIDATION_ERROR, e.getErrorCode());
        assertTrue(e.getMessage().contains("Bun"));
    }

    @Test
    void createOrderRejectsUnknownOptionId() {
        stubBasicDish(1L);
        when(menuRepo.listGroupsByDishId(1L)).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(1L)).thenReturn(List.of());
        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.createOrder(7L, request("key-opt2", "Lunch",
                        List.of(new OrderItemRequest(1L, List.of(999L), 1)))));
        assertEquals(ErrorCode.VALIDATION_ERROR, e.getErrorCode());
    }

    @Test
    void idempotentRetryReturnsExistingOrderWithoutCreatingAnother() {
        OrderDO existing = new OrderDO();
        existing.setId(50L);
        existing.setOrderNo("WBEXISTING");
        existing.setUserId(7L);
        existing.setTotalAmount(new BigDecimal("22.00"));
        existing.setStatus("Pending");
        existing.setDeliveryDate(today);
        existing.setMealPeriod("Lunch");
        existing.setAddress("Building A");
        when(orderRepo.findByUserIdAndIdempotencyKey(7L, "same-key")).thenReturn(existing);
        when(orderRepo.listItemsByOrderId(50L)).thenReturn(List.of());

        OrderBO result = orderService.createOrder(7L, request("same-key", "Lunch",
                List.of(new OrderItemRequest(1L, List.of(), 1))));

        assertEquals("WBEXISTING", result.orderNo());
        verify(orderRepo, never()).insertOrder(any());
        verify(menuRepo, never()).deductStock(any(), anyLong(), anyInt());
    }

    @Test
    void duplicateActiveOrderIsRejected() {
        OrderDO active = new OrderDO();
        active.setId(9L);
        active.setOrderNo("WBACTIVE");
        when(orderRepo.findActiveOrder(7L, today, "Lunch")).thenReturn(active);
        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.createOrder(7L, request("key-active", "Lunch",
                        List.of(new OrderItemRequest(1L, List.of(), 1)))));
        assertEquals(ErrorCode.ORDER_ALREADY_EXISTS, e.getErrorCode());
    }

    @Test
    void cutoffSwitchAppliesOnOrderCreation() {
        Clock lateMorning = Clock.fixed(
                LocalDateTime.of(2026, 12, 19, 10, 30).atZone(ZoneId.of("Asia/Shanghai")).toInstant(),
                ZoneId.of("Asia/Shanghai"));
        init(lateMorning);
        stubBasicDish(1L);
        OrderBO result = orderService.createOrder(7L, request("key-cutoff", "Lunch",
                List.of(new OrderItemRequest(1L, List.of(), 1))));
        assertEquals(today, result.deliveryDate());
        assertEquals("Dinner", result.mealPeriod());
    }

    @Test
    void insufficientStockRejectsOrder() {
        when(menuRepo.findDishById(1L)).thenReturn(dish(1L, "Kung Pao Chicken", "22.00"));
        when(menuRepo.findDailyMenuRow(today, 1L)).thenReturn(menuRow(1L, 1));
        stubStockLock(menuRow(1L, 1));
        when(menuRepo.listGroupsByDishId(1L)).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(1L)).thenReturn(List.of());
        BusinessException e = assertThrows(InsufficientStockException.class,
                () -> orderService.createOrder(7L, request("key-stock", "Lunch",
                        List.of(new OrderItemRequest(1L, List.of(), 2)))));
        assertEquals(ErrorCode.INSUFFICIENT_STOCK, e.getErrorCode());
        verify(menuRepo, never()).deductStock(any(), anyLong(), anyInt());
        verify(orderRepo, never()).insertOrder(any());
    }

    @Test
    void aggregatesSameDishAcrossOptionLines() {
        DishDO dish = dish(1L, "Kung Pao Chicken", "22.00");
        when(menuRepo.findDishById(1L)).thenReturn(dish);
        when(menuRepo.findDailyMenuRow(today, 1L)).thenReturn(menuRow(1L, 2));
        stubStockLock(menuRow(1L, 2));
        when(menuRepo.listGroupsByDishId(1L)).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(1L)).thenReturn(List.of());

        InsufficientStockException e = assertThrows(InsufficientStockException.class,
                () -> orderService.createOrder(7L, request("key-agg", "Lunch", List.of(
                        new OrderItemRequest(1L, List.of(), 2),
                        new OrderItemRequest(1L, List.of(), 1)))));

        assertEquals(1, e.getShortages().size());
        StockShortageDTO shortage = e.getShortages().get(0);
        assertEquals(1L, shortage.dishId());
        assertEquals(3, shortage.requestedQuantity());
        assertEquals(2, shortage.remainingStock());
        verify(menuRepo, never()).deductStock(any(), anyLong(), anyInt());
        verify(orderRepo, never()).insertOrder(any());
    }

    @Test
    void reportsAllInsufficientDishes() {
        when(menuRepo.findDishById(1L)).thenReturn(dish(1L, "Kung Pao Chicken", "22.00"));
        when(menuRepo.findDishById(2L)).thenReturn(dish(2L, "Caesar Salad", "28.50"));
        when(menuRepo.findDailyMenuRow(today, 1L)).thenReturn(menuRow(1L, 1));
        when(menuRepo.findDailyMenuRow(today, 2L)).thenReturn(menuRow(2L, 0));
        stubStockLock(menuRow(1L, 1), menuRow(2L, 0));
        when(menuRepo.listGroupsByDishId(anyLong())).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(anyLong())).thenReturn(List.of());

        InsufficientStockException e = assertThrows(InsufficientStockException.class,
                () -> orderService.createOrder(7L, request("key-all", "Lunch", List.of(
                        new OrderItemRequest(1L, List.of(), 2),
                        new OrderItemRequest(2L, List.of(), 1)))));

        assertEquals(2, e.getShortages().size());
        assertEquals(1L, e.getShortages().get(0).dishId());
        assertEquals(2L, e.getShortages().get(1).dishId());
        assertTrue(e.getMessage().contains("Kung Pao Chicken"));
        assertTrue(e.getMessage().contains("Caesar Salad"));
        assertTrue(e.getMessage().contains("requested 2"));
        assertTrue(e.getMessage().contains("requested 1"));
        verify(orderRepo, never()).insertOrder(any());
    }

    @Test
    void concurrentDeductFailureThrowsInsufficientStock() {
        stubBasicDish(1L);
        when(menuRepo.deductStock(today, 1L, 2)).thenReturn(false);

        InsufficientStockException e = assertThrows(InsufficientStockException.class,
                () -> orderService.createOrder(7L, request("key-race", "Lunch",
                        List.of(new OrderItemRequest(1L, List.of(), 2)))));

        assertEquals(ErrorCode.INSUFFICIENT_STOCK, e.getErrorCode());
        assertEquals(1, e.getShortages().size());
        assertEquals(2, e.getShortages().get(0).requestedQuantity());
        verify(orderRepo, never()).insertOrder(any());
    }

    @Test
    void cancelNonPendingOrderIsRejected() {
        OrderDO order = new OrderDO();
        order.setId(5L);
        order.setUserId(7L);
        order.setStatus("Confirmed");
        order.setDeliveryDate(today);
        when(orderRepo.findById(5L)).thenReturn(order);
        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.cancelOrder(7L, 5L));
        assertEquals(ErrorCode.INVALID_ORDER_STATUS, e.getErrorCode());
        verify(orderRepo, never()).cancelIfPending(anyLong(), anyLong(), any());
    }

    @Test
    void cancelPendingOrderRestoresStock() {
        OrderDO order = new OrderDO();
        order.setId(5L);
        order.setUserId(7L);
        order.setStatus("Pending");
        order.setDeliveryDate(today);
        order.setTotalAmount(new BigDecimal("44.00"));
        order.setMealPeriod("Lunch");
        order.setAddress("Building A");
        when(orderRepo.findById(5L)).thenReturn(order);
        when(orderRepo.cancelIfPending(eq(5L), eq(7L), any())).thenReturn(true);
        OrderItemDO item = new OrderItemDO();
        item.setDishId(1L);
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("22.00"));
        item.setOptionsPrice(BigDecimal.ZERO);
        item.setSubtotal(new BigDecimal("44.00"));
        when(orderRepo.listItemsByOrderId(5L)).thenReturn(List.of(item));

        OrderBO result = orderService.cancelOrder(7L, 5L);

        assertEquals("Cancelled", result.status());
        verify(orderRepo).cancelIfPending(eq(5L), eq(7L), any());
        verify(menuRepo).restoreStock(today, 1L, 2);
        verify(menuCache).evictAll();
        verify(stockEventPublisher).publishSnapshot(today);
    }

    @Test
    void cancelWhenConditionalUpdateLosesRaceDoesNotRestoreStock() {
        OrderDO order = new OrderDO();
        order.setId(5L);
        order.setUserId(7L);
        order.setStatus("Pending");
        order.setDeliveryDate(today);
        when(orderRepo.findById(5L)).thenReturn(order);
        when(orderRepo.cancelIfPending(eq(5L), eq(7L), any())).thenReturn(false);

        BusinessException e = assertThrows(BusinessException.class,
                () -> orderService.cancelOrder(7L, 5L));

        assertEquals(ErrorCode.INVALID_ORDER_STATUS, e.getErrorCode());
        verify(menuRepo, never()).restoreStock(any(), anyLong(), anyInt());
        verify(stockEventPublisher, never()).publishSnapshot(any());
    }

    @Test
    void checkoutInfoMarksAutoSwitchedMeal() {
        Clock lateMorning = Clock.fixed(
                LocalDateTime.of(2026, 12, 19, 10, 30).atZone(ZoneId.of("Asia/Shanghai")).toInstant(),
                ZoneId.of("Asia/Shanghai"));
        init(lateMorning);
        when(orderRepo.listAddresses(7L)).thenReturn(List.of("Building A"));
        when(preferenceService.get(7L)).thenReturn(new PreferenceDTO(List.of(), List.of(), null, null, "15.00", "30.00", false));
        var info = orderService.getCheckoutInfo(7L, today, "Lunch");
        assertEquals(today, info.effectiveDate());
        assertEquals("Dinner", info.effectiveMeal());
        assertTrue(info.autoSwitched());
        assertEquals(List.of("Building A"), info.addresses());
        assertEquals("30.00", info.budgetMax());
    }
}
