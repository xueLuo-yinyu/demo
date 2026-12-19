package com.webox.order;

import com.webox.order.model.ResolvedMeal;
import com.webox.order.service.CutoffPolicy;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CutoffPolicyTest {
    private final CutoffPolicy policy = new CutoffPolicy();
    private final LocalDate today = LocalDate.of(2026, 12, 19);

    private ResolvedMeal resolve(String meal, int hour, int minute) {
        return policy.resolve(today, meal, LocalDateTime.of(today, LocalTime.of(hour, minute)));
    }

    @Test
    void lunchBeforeCutoffStaysLunch() {
        ResolvedMeal result = resolve("Lunch", 9, 59);
        assertEquals(today, result.date());
        assertEquals("Lunch", result.mealPeriod());
    }

    @Test
    void lunchAtExactlyTenIsClosedAndSwitchesToDinner() {
        ResolvedMeal result = resolve("Lunch", 10, 0);
        assertEquals(today, result.date());
        assertEquals("Dinner", result.mealPeriod());
    }

    @Test
    void lunchAfterTenBeforeFifteenSwitchesToSameDayDinner() {
        ResolvedMeal result = resolve("Lunch", 10, 30);
        assertEquals(today, result.date());
        assertEquals("Dinner", result.mealPeriod());
    }

    @Test
    void dinnerBeforeFifteenStaysDinner() {
        ResolvedMeal result = resolve("Dinner", 14, 59);
        assertEquals(today, result.date());
        assertEquals("Dinner", result.mealPeriod());
    }

    @Test
    void dinnerAtExactlyFifteenSwitchesToNextDayLunch() {
        ResolvedMeal result = resolve("Dinner", 15, 0);
        assertEquals(today.plusDays(1), result.date());
        assertEquals("Lunch", result.mealPeriod());
    }

    @Test
    void lunchAfterFifteenSwitchesToNextDayLunch() {
        ResolvedMeal result = resolve("Lunch", 15, 1);
        assertEquals(today.plusDays(1), result.date());
        assertEquals("Lunch", result.mealPeriod());
    }

    @Test
    void futureDateIsNotShifted() {
        LocalDate tomorrow = today.plusDays(1);
        ResolvedMeal result = policy.resolve(tomorrow, "Lunch",
                LocalDateTime.of(today, LocalTime.of(16, 0)));
        assertEquals(tomorrow, result.date());
        assertEquals("Lunch", result.mealPeriod());
    }
}
