package com.webox.admin.model;

public record AdminDailyMenuItemDTO(
        Long dishId,
        String name,
        String price,
        boolean onShelf,
        Integer totalStock,
        Integer remainingStock
) {
}
