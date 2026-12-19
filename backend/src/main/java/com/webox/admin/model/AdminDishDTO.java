package com.webox.admin.model;

import com.webox.menu.model.OptionGroupDTO;

import java.util.List;

public record AdminDishDTO(
        Long id,
        String name,
        String description,
        String price,
        String category,
        String protein,
        String spiceLevel,
        String imageUrl,
        boolean onShelf,
        List<String> allergens,
        List<OptionGroupDTO> optionGroups
) {
}
