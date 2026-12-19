package com.webox.order.model;

public record StockShortageDTO(
        Long dishId,
        String dishName,
        int requestedQuantity,
        int remainingStock
) {
}
