package com.webox.common.enums;

import java.util.Arrays;

public enum SpiceLevel {
    NONE("None"),
    MILD("Mild"),
    MEDIUM("Medium"),
    HOT("Hot");

    private final String value;

    SpiceLevel(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static SpiceLevel fromValue(String value) {
        return Arrays.stream(values())
                .filter(s -> s.value.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid spice level: " + value));
    }
}
