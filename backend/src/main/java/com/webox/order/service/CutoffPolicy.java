package com.webox.order.service;

import com.webox.order.model.ResolvedMeal;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Component
public class CutoffPolicy {
    public static final LocalTime LUNCH_CUTOFF = LocalTime.of(10, 0);
    public static final LocalTime DINNER_CUTOFF = LocalTime.of(15, 0);

    public ResolvedMeal resolve(LocalDate selectedDate, String selectedMeal, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        LocalDate baseDate = selectedDate == null || selectedDate.isBefore(today) ? today : selectedDate;
        boolean lunch = "Lunch".equalsIgnoreCase(selectedMeal);
        boolean dinner = "Dinner".equalsIgnoreCase(selectedMeal);
        if (!lunch && !dinner) {
            throw new IllegalArgumentException("Invalid meal period: " + selectedMeal);
        }
        if (baseDate.isAfter(today)) {
            return new ResolvedMeal(baseDate, lunch ? "Lunch" : "Dinner");
        }
        if (lunch) {
            if (time.isBefore(LUNCH_CUTOFF)) {
                return new ResolvedMeal(baseDate, "Lunch");
            }
            if (time.isBefore(DINNER_CUTOFF)) {
                return new ResolvedMeal(baseDate, "Dinner");
            }
            return new ResolvedMeal(baseDate.plusDays(1), "Lunch");
        }
        if (time.isBefore(DINNER_CUTOFF)) {
            return new ResolvedMeal(baseDate, "Dinner");
        }
        return new ResolvedMeal(baseDate.plusDays(1), "Lunch");
    }
}
