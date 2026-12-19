package com.webox.order.model;

import java.util.List;

public record OrderItemBO(
        Long id,
        Long dishId,
        String dishName,
        String imageUrl,
        String unitPrice,
        String optionsPrice,
        Integer quantity,
        String subtotal,
        List<SelectedOptionDTO> options
) {
}
