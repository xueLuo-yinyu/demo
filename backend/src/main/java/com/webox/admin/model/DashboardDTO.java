package com.webox.admin.model;

import java.util.List;

public record DashboardDTO(
        String today,
        TodayOverviewDTO todayOverview,
        List<TopDishDTO> topDishes,
        MealDistributionDTO mealDistribution,
        List<TrendPointDTO> trend,
        List<LowStockDishDTO> lowStockDishes
) {
}
