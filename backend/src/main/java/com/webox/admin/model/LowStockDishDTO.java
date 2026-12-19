package com.webox.admin.model;

public record LowStockDishDTO(Long dishId, String name, int remainingStock, int totalStock, boolean soldOut) {
}
