package com.webox.preference.model;

import java.math.BigDecimal;

public class PreferenceDO {
    private Long userId;
    private String allergens;
    private String preferredCuisines;
    private String spicePreference;
    private String flavorPreference;
    private BigDecimal budgetMin;
    private BigDecimal budgetMax;
    private Boolean recommendEnabled;

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAllergens() { return allergens; }
    public void setAllergens(String allergens) { this.allergens = allergens; }
    public String getPreferredCuisines() { return preferredCuisines; }
    public void setPreferredCuisines(String preferredCuisines) { this.preferredCuisines = preferredCuisines; }
    public String getSpicePreference() { return spicePreference; }
    public void setSpicePreference(String spicePreference) { this.spicePreference = spicePreference; }
    public String getFlavorPreference() { return flavorPreference; }
    public void setFlavorPreference(String flavorPreference) { this.flavorPreference = flavorPreference; }
    public BigDecimal getBudgetMin() { return budgetMin; }
    public void setBudgetMin(BigDecimal budgetMin) { this.budgetMin = budgetMin; }
    public BigDecimal getBudgetMax() { return budgetMax; }
    public void setBudgetMax(BigDecimal budgetMax) { this.budgetMax = budgetMax; }
    public Boolean getRecommendEnabled() { return recommendEnabled; }
    public void setRecommendEnabled(Boolean recommendEnabled) { this.recommendEnabled = recommendEnabled; }
}
