package com.webox.ai.model;

import com.webox.menu.model.OptionGroupDTO;

import java.util.List;

public record AiRecommendationDTO(
        Long dishId,
        String name,
        String description,
        String price,
        String category,
        String protein,
        String spiceLevel,
        List<String> allergens,
        String imageUrl,
        Integer remainingStock,
        boolean lowStock,
        boolean soldOut,
        List<OptionGroupDTO> optionGroups,
        String reason
) {
}
