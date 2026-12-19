package com.webox.menu.service;

import com.webox.menu.model.DishDO;
import com.webox.menu.model.Recommendation;
import com.webox.preference.model.PreferenceDO;
import com.webox.preference.model.PreferenceDTO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class RecommendationService {

    public Recommendation evaluate(DishDO dish, PreferenceDO pref) {
        if (pref == null) {
            return new Recommendation(0, "A popular choice for today");
        }
        List<String> reasons = new ArrayList<>();
        int score = 0;

        List<String> cuisines = PreferenceDTO.splitCsv(pref.getPreferredCuisines());
        if (cuisines.stream().anyMatch(c -> c.equalsIgnoreCase(dish.getCategory()))) {
            score += 30;
            reasons.add("Matches your " + dish.getCategory() + " preference");
        }
        if (pref.getSpicePreference() != null && pref.getSpicePreference().equalsIgnoreCase(dish.getSpiceLevel())) {
            score += 20;
            reasons.add("matches your " + dish.getSpiceLevel() + " spice level");
        }
        if (pref.getBudgetMax() != null && dish.getPrice() != null
                && dish.getPrice().compareTo(pref.getBudgetMax()) <= 0) {
            score += 10;
            reasons.add("fits your per-meal budget");
        }
        if (pref.getFlavorPreference() != null && flavorMatches(pref.getFlavorPreference(), dish.getSpiceLevel())) {
            score += 5;
            reasons.add("matches your " + pref.getFlavorPreference() + " flavor profile");
        }
        if (reasons.isEmpty()) {
            return new Recommendation(score, "A balanced choice from today's menu");
        }
        String reason = capitalize(joinReasons(reasons));
        return new Recommendation(score, reason);
    }

    private boolean flavorMatches(String flavor, String spiceLevel) {
        if (flavor == null || spiceLevel == null) {
            return false;
        }
        return switch (flavor.toLowerCase()) {
            case "light" -> spiceLevel.equalsIgnoreCase("None") || spiceLevel.equalsIgnoreCase("Mild");
            case "medium" -> spiceLevel.equalsIgnoreCase("Mild") || spiceLevel.equalsIgnoreCase("Medium");
            case "rich" -> spiceLevel.equalsIgnoreCase("Medium") || spiceLevel.equalsIgnoreCase("Hot");
            default -> false;
        };
    }

    private String joinReasons(List<String> reasons) {
        if (reasons.size() == 1) {
            return reasons.get(0);
        }
        if (reasons.size() == 2) {
            return reasons.get(0) + " and " + reasons.get(1);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < reasons.size(); i++) {
            if (i > 0) {
                sb.append(i == reasons.size() - 1 ? ", and " : ", ");
            }
            sb.append(reasons.get(i));
        }
        return sb.toString();
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
