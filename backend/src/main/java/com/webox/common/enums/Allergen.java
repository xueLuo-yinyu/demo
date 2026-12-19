package com.webox.common.enums;

import java.util.Arrays;

public enum Allergen {
    PEANUTS("Peanuts"),
    DAIRY("Dairy"),
    EGG("Egg"),
    GLUTEN("Gluten"),
    SOY("Soy"),
    FISH("Fish"),
    SHELLFISH("Shellfish");

    private final String value;

    Allergen(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static Allergen fromValue(String value) {
        return Arrays.stream(values())
                .filter(a -> a.value.equalsIgnoreCase(value == null ? "" : value.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Invalid allergen: " + value));
    }
}
