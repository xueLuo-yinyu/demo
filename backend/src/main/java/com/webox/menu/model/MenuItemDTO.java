package com.webox.menu.model;

import java.util.List;

public record MenuItemDTO(
        Long id,
        String name,
        String description,
        String price,
        String category,
        String protein,
        String spiceLevel,
        List<String> allergens,
        String imageUrl,
        Integer remainingStock,
        boolean soldOut,
        boolean lowStock,
        List<OptionGroupDTO> optionGroups,
        Integer recommendationScore,
        String recommendationReason
) {
    public MenuItemDTO withRecommendation(Integer score, String reason) {
        return new MenuItemDTO(id, name, description, price, category, protein, spiceLevel, allergens,
                imageUrl, remainingStock, soldOut, lowStock, optionGroups, score, reason);
    }
}
