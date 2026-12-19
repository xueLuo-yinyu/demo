package com.webox.common.exception;

import com.webox.order.model.StockShortageDTO;

import java.util.List;
import java.util.stream.Collectors;

public class InsufficientStockException extends BusinessException {
    private final List<StockShortageDTO> shortages;

    public InsufficientStockException(List<StockShortageDTO> shortages) {
        super(ErrorCode.INSUFFICIENT_STOCK, buildMessage(shortages));
        this.shortages = List.copyOf(shortages);
    }

    public List<StockShortageDTO> getShortages() {
        return shortages;
    }

    private static String buildMessage(List<StockShortageDTO> shortages) {
        return "Insufficient stock for: " + shortages.stream()
                .map(s -> s.dishName() + " (requested " + s.requestedQuantity()
                        + ", only " + s.remainingStock() + " left)")
                .collect(Collectors.joining(", "));
    }
}
