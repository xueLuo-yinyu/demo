package com.webox.menu;

import com.webox.menu.model.DishDO;
import com.webox.menu.model.Recommendation;
import com.webox.menu.service.RecommendationService;
import com.webox.preference.model.PreferenceDO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationServiceTest {
    private final RecommendationService service = new RecommendationService();

    private DishDO dish(String category, String spice, String price) {
        DishDO dish = new DishDO();
        dish.setName("Test Dish");
        dish.setCategory(category);
        dish.setSpiceLevel(spice);
        dish.setPrice(new BigDecimal(price));
        return dish;
    }

    @Test
    void matchesCuisineAndSpiceWithEnglishReason() {
        PreferenceDO pref = new PreferenceDO();
        pref.setPreferredCuisines("Japanese,Chinese");
        pref.setSpicePreference("None");
        Recommendation rec = service.evaluate(dish("Japanese", "None", "45.00"), pref);
        assertTrue(rec.score() >= 50);
        assertTrue(rec.reason().contains("Japanese"));
        assertTrue(rec.reason().contains("None"));
    }

    @Test
    void budgetMatchAddsScore() {
        PreferenceDO pref = new PreferenceDO();
        pref.setBudgetMax(new BigDecimal("30.00"));
        Recommendation rec = service.evaluate(dish("Western", "None", "26.50"), pref);
        assertTrue(rec.reason().toLowerCase().contains("budget"));
    }

    @Test
    void noMatchReturnsFriendlyEnglishFallback() {
        PreferenceDO pref = new PreferenceDO();
        pref.setPreferredCuisines("Korean");
        pref.setSpicePreference("Hot");
        Recommendation rec = service.evaluate(dish("Japanese", "None", "45.00"), pref);
        assertEquals(0, rec.score());
        assertNotNull(rec.reason());
        assertFalse(rec.reason().isBlank());
    }

    @Test
    void nullPreferenceReturnsDefaultRecommendation() {
        Recommendation rec = service.evaluate(dish("Chinese", "Medium", "22.00"), null);
        assertEquals(0, rec.score());
        assertNotNull(rec.reason());
    }
}
