package com.webox.preference.model;

import java.math.BigDecimal;
import java.util.List;

public record PreferenceRequest(
        List<String> allergens,
        List<String> preferredCuisines,
        String spicePreference,
        String flavorPreference,
        BigDecimal budgetMin,
        BigDecimal budgetMax,
        Boolean recommendEnabled
) {
}
