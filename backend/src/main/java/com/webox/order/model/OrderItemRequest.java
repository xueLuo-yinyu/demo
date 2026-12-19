package com.webox.order.model;

import java.util.List;

public record OrderItemRequest(Long dishId, List<Long> optionIds, Integer quantity) {
}
