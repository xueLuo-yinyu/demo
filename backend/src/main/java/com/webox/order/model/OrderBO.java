package com.webox.order.model;

import java.util.List;

public record OrderBO(
        Long id,
        String orderNo,
        java.time.LocalDate deliveryDate,
        String mealPeriod,
        String address,
        String status,
        String totalAmount,
        String createdAt,
        List<OrderItemBO> items
) {
}
