package com.webox.order.model;

import java.time.LocalDate;

public record ResolvedMeal(LocalDate date, String mealPeriod) {
}
