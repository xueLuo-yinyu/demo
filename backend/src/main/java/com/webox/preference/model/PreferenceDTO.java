package com.webox.preference.model;

import com.webox.common.util.MoneyUtils;

import java.util.List;

public record PreferenceDTO(
        List<String> allergens,
        List<String> preferredCuisines,
        String spicePreference,
        String flavorPreference,
        String budgetMin,
        String budgetMax,
        boolean recommendEnabled
) {
    public static PreferenceDTO empty() {
        return new PreferenceDTO(List.of(), List.of(), null, null, null, null, false);
    }

    public static PreferenceDTO fromDO(PreferenceDO pref) {
        if (pref == null) {
            return empty();
        }
        return new PreferenceDTO(
                splitCsv(pref.getAllergens()),
                splitCsv(pref.getPreferredCuisines()),
                pref.getSpicePreference(),
                pref.getFlavorPreference(),
                pref.getBudgetMin() == null ? null : MoneyUtils.format(pref.getBudgetMin()),
                pref.getBudgetMax() == null ? null : MoneyUtils.format(pref.getBudgetMax()),
                Boolean.TRUE.equals(pref.getRecommendEnabled())
        );
    }

    public static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
