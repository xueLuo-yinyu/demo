package com.webox.admin;

import com.webox.admin.model.DailyMenuItemRequest;
import com.webox.admin.model.DashboardDTO;
import com.webox.admin.model.SetDailyMenuRequest;
import com.webox.admin.service.AdminService;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.repo.MenuRepo;
import com.webox.menu.service.MenuCache;
import com.webox.menu.service.StockEventPublisher;
import com.webox.order.model.DailyStatDO;
import com.webox.order.model.MealPeriodCountDO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.StatusCountDO;
import com.webox.order.model.TopDishDO;
import com.webox.order.repo.OrderRepo;
import com.webox.order.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminServiceTest {
    private MenuRepo menuRepo;
    private OrderRepo orderRepo;
    private OrderService orderService;
    private MenuCache menuCache;
    private StockEventPublisher stockEventPublisher;
    private AdminService adminService;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-19T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final LocalDate today = LocalDate.of(2026, 12, 19);

    @BeforeEach
    void setUp() {
        menuRepo = mock(MenuRepo.class);
        orderRepo = mock(OrderRepo.class);
        orderService = mock(OrderService.class);
        menuCache = mock(MenuCache.class);
        stockEventPublisher = mock(StockEventPublisher.class);
        adminService = new AdminService(menuRepo, orderRepo, orderService, menuCache, stockEventPublisher,
                clock, "./target/test-uploads");
    }

    private StatusCountDO statusCount(String status, long count) {
        StatusCountDO sc = new StatusCountDO();
        sc.setStatus(status);
        sc.setCount(count);
        return sc;
    }

    private MealPeriodCountDO mealCount(String meal, long count) {
        MealPeriodCountDO mc = new MealPeriodCountDO();
        mc.setMealPeriod(meal);
        mc.setCount(count);
        return mc;
    }

    private DailyStatDO dailyStat(LocalDate date, long count, String revenue) {
        DailyStatDO ds = new DailyStatDO();
        ds.setStatDate(date);
        ds.setOrderCount(count);
        ds.setRevenue(new BigDecimal(revenue));
        return ds;
    }

    private DailyMenuRowDO lowStockRow(long dishId, String name, int total, int remaining) {
        DailyMenuRowDO row = new DailyMenuRowDO();
        row.setDishId(dishId);
        row.setDishName(name);
        row.setTotalStock(total);
        row.setRemainingStock(remaining);
        return row;
    }

    @Test
    void dashboardAssemblesTodayOverview() {
        when(orderRepo.countOrdersBetween(any(), any())).thenReturn(4L);
        when(orderRepo.sumRevenueBetween(any(), any())).thenReturn(new BigDecimal("88.00"));
        when(orderRepo.countByStatusBetween(any(), any())).thenReturn(List.of(
                statusCount("Pending", 1), statusCount("Confirmed", 1),
                statusCount("Completed", 1), statusCount("Cancelled", 1)));
        when(orderRepo.topDishes()).thenReturn(List.of());
        when(orderRepo.countByMealPeriodBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.dailyStatsBetween(any(), any())).thenReturn(List.of());
        when(menuRepo.listLowStockRows(today, 3)).thenReturn(List.of());

        DashboardDTO dashboard = adminService.dashboard();

        assertEquals("2026-12-19", dashboard.today());
        assertEquals(4L, dashboard.todayOverview().totalOrders());
        assertEquals("88.00", dashboard.todayOverview().totalRevenue());
        assertEquals(1L, dashboard.todayOverview().completedOrders());
        assertEquals(2L, dashboard.todayOverview().pendingOrders());
        assertEquals(1L, dashboard.todayOverview().cancelledOrders());
        verify(orderRepo).countOrdersBetween(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    @Test
    void dashboardTrendFillsMissingDaysWithZero() {
        LocalDate fiveDaysAgo = today.minusDays(5);
        when(orderRepo.countOrdersBetween(any(), any())).thenReturn(2L);
        when(orderRepo.sumRevenueBetween(any(), any())).thenReturn(new BigDecimal("44.00"));
        when(orderRepo.countByStatusBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.topDishes()).thenReturn(List.of());
        when(orderRepo.countByMealPeriodBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.dailyStatsBetween(any(), any())).thenReturn(List.of(dailyStat(fiveDaysAgo, 2L, "44.00")));
        when(menuRepo.listLowStockRows(today, 3)).thenReturn(List.of());

        DashboardDTO dashboard = adminService.dashboard();

        assertEquals(7, dashboard.trend().size());
        assertEquals(today.minusDays(6).toString(), dashboard.trend().get(0).date());
        assertEquals(0L, dashboard.trend().get(0).orderCount());
        assertEquals("0.00", dashboard.trend().get(0).revenue());
        assertEquals(fiveDaysAgo.toString(), dashboard.trend().get(1).date());
        assertEquals(2L, dashboard.trend().get(1).orderCount());
        assertEquals("44.00", dashboard.trend().get(1).revenue());
        assertEquals(today.toString(), dashboard.trend().get(6).date());
        assertEquals(0L, dashboard.trend().get(6).orderCount());
        verify(orderRepo).dailyStatsBetween(today.minusDays(6).atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    @Test
    void dashboardMealDistributionDefaultsToZero() {
        when(orderRepo.countOrdersBetween(any(), any())).thenReturn(0L);
        when(orderRepo.sumRevenueBetween(any(), any())).thenReturn(null);
        when(orderRepo.countByStatusBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.topDishes()).thenReturn(List.of());
        when(orderRepo.countByMealPeriodBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.dailyStatsBetween(any(), any())).thenReturn(List.of());
        when(menuRepo.listLowStockRows(today, 3)).thenReturn(List.of());

        DashboardDTO dashboard = adminService.dashboard();

        assertEquals(0L, dashboard.mealDistribution().lunch());
        assertEquals(0L, dashboard.mealDistribution().dinner());
        assertEquals("0.00", dashboard.todayOverview().totalRevenue());
    }

    @Test
    void dashboardTopDishesMealDistributionAndLowStock() {
        TopDishDO top = new TopDishDO();
        top.setName("Kung Pao Chicken");
        top.setQuantity(3L);
        top.setRevenue(new BigDecimal("66.00"));
        when(orderRepo.countOrdersBetween(any(), any())).thenReturn(3L);
        when(orderRepo.sumRevenueBetween(any(), any())).thenReturn(new BigDecimal("94.50"));
        when(orderRepo.countByStatusBetween(any(), any())).thenReturn(List.of());
        when(orderRepo.topDishes()).thenReturn(List.of(top));
        when(orderRepo.countByMealPeriodBetween(any(), any())).thenReturn(List.of(
                mealCount("Lunch", 2), mealCount("Dinner", 1)));
        when(orderRepo.dailyStatsBetween(any(), any())).thenReturn(List.of());
        when(menuRepo.listLowStockRows(today, 3)).thenReturn(List.of(
                lowStockRow(2L, "Caesar Salad", 20, 0),
                lowStockRow(3L, "Salmon Sashimi Set", 20, 2)));

        DashboardDTO dashboard = adminService.dashboard();

        assertEquals("Kung Pao Chicken", dashboard.topDishes().get(0).name());
        assertEquals(3L, dashboard.topDishes().get(0).quantity());
        assertEquals("66.00", dashboard.topDishes().get(0).revenue());
        assertEquals(2L, dashboard.mealDistribution().lunch());
        assertEquals(1L, dashboard.mealDistribution().dinner());
        assertEquals(2, dashboard.lowStockDishes().size());
        assertTrue(dashboard.lowStockDishes().get(0).soldOut());
        assertEquals(0, dashboard.lowStockDishes().get(0).remainingStock());
        assertEquals("Caesar Salad", dashboard.lowStockDishes().get(0).name());
        assertFalse(dashboard.lowStockDishes().get(1).soldOut());
        assertEquals(2, dashboard.lowStockDishes().get(1).remainingStock());
    }

    private OrderDO order(String status) {
        OrderDO order = new OrderDO();
        order.setId(10L);
        order.setUserId(7L);
        order.setStatus(status);
        order.setDeliveryDate(today);
        order.setMealPeriod("Lunch");
        order.setAddress("Building A");
        order.setTotalAmount(new BigDecimal("22.00"));
        return order;
    }

    @Test
    void pendingOrderCanBeConfirmed() {
        when(orderRepo.findById(10L)).thenReturn(order("Pending"));
        when(orderRepo.updateStatusIfCurrent(eq(10L), eq("Pending"), eq("Confirmed"), any())).thenReturn(true);
        when(orderRepo.listItemsByOrderId(10L)).thenReturn(List.of());
        adminService.updateOrderStatus(10L, "Confirmed");
        verify(orderRepo).updateStatusIfCurrent(eq(10L), eq("Pending"), eq("Confirmed"), any());
        verify(menuRepo, never()).restoreStock(any(), anyLong(), anyInt());
    }

    @Test
    void pendingOrderCannotJumpToCompleted() {
        when(orderRepo.findById(10L)).thenReturn(order("Pending"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> adminService.updateOrderStatus(10L, "Completed"));
        assertEquals(ErrorCode.INVALID_ORDER_STATUS, e.getErrorCode());
    }

    @Test
    void cancelledOrderCannotChangeStatus() {
        when(orderRepo.findById(10L)).thenReturn(order("Cancelled"));
        BusinessException e = assertThrows(BusinessException.class,
                () -> adminService.updateOrderStatus(10L, "Confirmed"));
        assertEquals(ErrorCode.INVALID_ORDER_STATUS, e.getErrorCode());
    }

    @Test
    void adminCancelRestoresStock() {
        when(orderRepo.findById(10L)).thenReturn(order("Confirmed"));
        when(orderRepo.updateStatusIfCurrent(eq(10L), eq("Confirmed"), eq("Cancelled"), any())).thenReturn(true);
        OrderItemDO item = new OrderItemDO();
        item.setDishId(1L);
        item.setQuantity(2);
        when(orderRepo.listItemsByOrderId(10L)).thenReturn(List.of(item));
        adminService.updateOrderStatus(10L, "Cancelled");
        verify(menuRepo).restoreStock(today, 1L, 2);
        verify(menuCache).evictAll();
        verify(stockEventPublisher).publishSnapshot(today);
    }

    @Test
    void concurrentAdminCancelDoesNotRestoreTwice() {
        when(orderRepo.findById(10L)).thenReturn(order("Pending"));
        when(orderRepo.updateStatusIfCurrent(eq(10L), eq("Pending"), eq("Cancelled"), any())).thenReturn(false);

        BusinessException e = assertThrows(BusinessException.class,
                () -> adminService.updateOrderStatus(10L, "Cancelled"));

        assertEquals(ErrorCode.INVALID_ORDER_STATUS, e.getErrorCode());
        verify(menuRepo, never()).restoreStock(any(), anyLong(), anyInt());
        verify(stockEventPublisher, never()).publishSnapshot(any());
    }

    @Test
    void setDailyMenuReplacesExistingRowsAndEvictsCache() {
        DishDO dish = new DishDO();
        dish.setId(2L);
        dish.setName("Caesar Salad");
        dish.setPrice(new BigDecimal("28.50"));
        dish.setOnShelf(true);
        when(menuRepo.findDishById(2L)).thenReturn(dish);
        DailyMenuRowDO existing = new DailyMenuRowDO();
        existing.setId(11L);
        existing.setDishId(1L);
        existing.setDishName("Kung Pao");
        existing.setPrice(new BigDecimal("22.00"));
        existing.setOnShelf(true);
        when(menuRepo.listDailyMenuRowsByDate(today)).thenReturn(List.of(existing));

        adminService.setDailyMenu(new SetDailyMenuRequest(today,
                List.of(new DailyMenuItemRequest(2L, 20))));

        verify(menuRepo).deleteDailyMenuById(11L);
        verify(menuRepo).upsertDailyMenu(today, 2L, 20);
        verify(menuCache).evictAll();
        verify(stockEventPublisher).publishSnapshot(today);
    }

    @Test
    void setOnShelfEvictsMenuCache() {
        DishDO dish = new DishDO();
        dish.setId(1L);
        dish.setName("Kung Pao");
        dish.setPrice(new BigDecimal("22.00"));
        dish.setOnShelf(false);
        when(menuRepo.findDishById(1L)).thenReturn(dish);
        when(menuRepo.listAllergensByDishId(1L)).thenReturn(List.of());
        when(menuRepo.listGroupsByDishId(1L)).thenReturn(List.of());
        when(menuRepo.listOptionsByDishId(1L)).thenReturn(List.of());
        adminService.setOnShelf(1L, false);
        verify(menuRepo).updateOnShelf(1L, false);
        verify(menuCache).evictAll();
        verify(stockEventPublisher).publishSnapshot(today);
    }
}
