package com.webox.order.model;

import java.util.List;

public record InsufficientStockDTO(List<StockShortageDTO> items) {
}
