package com.webox.order.model;

import java.time.LocalDate;
import java.util.List;

public record CreateOrderRequest(
        String idempotencyKey,
        LocalDate deliveryDate,
        String mealPeriod,
        String address,
        List<OrderItemRequest> items
) {
}
