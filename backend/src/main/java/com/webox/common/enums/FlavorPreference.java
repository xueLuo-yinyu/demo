package com.webox.common.enums;

import java.util.Arrays;

public enum FlavorPreference {
    LIGHT("Light"),
    MEDIUM("Medium"),
    RICH("Rich");

    private final String value;

    FlavorPreference(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static FlavorPreference fromValue(String value) {
        return Arrays.stream(values())
                .filter(f -> f.value.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid flavor preference: " + value));
    }
}
