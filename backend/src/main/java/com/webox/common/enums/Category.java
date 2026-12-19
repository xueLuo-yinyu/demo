package com.webox.common.enums;

import java.util.Arrays;

public enum Category {
    CHINESE("Chinese"),
    WESTERN("Western"),
    JAPANESE("Japanese"),
    LIGHT_MEAL("Light Meal"),
    KOREAN("Korean"),
    SOUTHEAST_ASIAN("Southeast Asian");

    private final String value;

    Category(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static Category fromValue(String value) {
        return Arrays.stream(values())
                .filter(c -> c.value.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid category: " + value));
    }
}
