package com.webox.common.enums;

import java.util.Arrays;

public enum MealPeriod {
    LUNCH("Lunch"),
    DINNER("Dinner");

    private final String value;

    MealPeriod(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static MealPeriod fromValue(String value) {
        return Arrays.stream(values())
                .filter(m -> m.value.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid meal period: " + value));
    }
}
