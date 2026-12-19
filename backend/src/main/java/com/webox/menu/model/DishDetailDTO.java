package com.webox.menu.model;

import java.util.List;

public record DishDetailDTO(
        Long id,
        String name,
        String description,
        String price,
        String category,
        String protein,
        String spiceLevel,
        List<String> allergens,
        String imageUrl,
        boolean onShelf,
        Integer remainingStock,
        boolean soldOut,
        List<OptionGroupDTO> optionGroups
) {
}
