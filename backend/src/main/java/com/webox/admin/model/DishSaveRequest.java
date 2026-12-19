package com.webox.admin.model;

import java.math.BigDecimal;
import java.util.List;

public record DishSaveRequest(
        String name,
        String description,
        BigDecimal price,
        String category,
        String protein,
        String spiceLevel,
        String imageUrl,
        Boolean onShelf,
        List<String> allergens,
        List<OptionGroupRequest> optionGroups
) {
}
