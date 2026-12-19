package com.webox.menu.model;

public record StockSnapshotItemDTO(
        Long dishId,
        Integer remainingStock,
        boolean lowStock,
        boolean soldOut
) {
}
