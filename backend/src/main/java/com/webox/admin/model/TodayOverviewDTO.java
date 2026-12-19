package com.webox.admin.model;

public record TodayOverviewDTO(
        long totalOrders,
        String totalRevenue,
        long completedOrders,
        long pendingOrders,
        long cancelledOrders
) {
}
