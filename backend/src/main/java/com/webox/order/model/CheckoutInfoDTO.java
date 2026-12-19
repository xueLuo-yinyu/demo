package com.webox.order.model;

import java.time.LocalDate;
import java.util.List;

public record CheckoutInfoDTO(
        LocalDate effectiveDate,
        String effectiveMeal,
        boolean autoSwitched,
        ExistingOrder existingOrder,
        List<String> addresses,
        String budgetMin,
        String budgetMax,
        String serverTime
) {
    public record ExistingOrder(Long id, String orderNo, String status) {
    }
}
