package com.webox.menu;

import com.webox.common.exception.BusinessException;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishAllergenDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import com.webox.menu.model.MenuItemDTO;
import com.webox.menu.model.MenuResponse;
import com.webox.menu.repo.MenuRepo;
import com.webox.menu.service.MenuCache;
import com.webox.menu.service.MenuService;
import com.webox.menu.service.RecommendationService;
import com.webox.preference.model.PreferenceDO;
import com.webox.preference.service.PreferenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MenuServiceTest {
    private MenuRepo menuRepo;
    private MenuCache menuCache;
    private PreferenceService preferenceService;
    private MenuService menuService;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-19T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final LocalDate today = LocalDate.of(2026, 12, 19);

    private DailyMenuRowDO row(long dishId, String name, String desc, String price, String category, int remaining) {
        DailyMenuRowDO r = new DailyMenuRowDO();
        r.setId(dishId);
        r.setMenuDate(today);
        r.setDishId(dishId);
        r.setDishName(name);
        r.setDishDescription(desc);
        r.setPrice(new BigDecimal(price));
        r.setCategory(category);
        r.setProtein("Chicken");
        r.setSpiceLevel("Medium");
        r.setImageUrl("/img.jpg");
        r.setOnShelf(true);
        r.setTotalStock(remaining);
        r.setRemainingStock(remaining);
        return r;
    }

    @BeforeEach
    void setUp() {
        menuRepo = mock(MenuRepo.class);
        menuCache = new MenuCache(60, clock);
        preferenceService = mock(PreferenceService.class);
        menuService = new MenuService(menuRepo, menuCache, new RecommendationService(), preferenceService, clock);

        DailyMenuRowDO kungPao = row(1, "Kung Pao Chicken", "Classic Sichuan dish with peanuts", "22.00", "Chinese", 50);
        DailyMenuRowDO salad = row(2, "Caesar Salad", "Fresh romaine lettuce", "28.50", "Light Meal", 0);
        DailyMenuRowDO salmon = row(3, "Salmon Sashimi Set", "Fresh salmon sashimi", "45.00", "Japanese", 10);
        when(menuRepo.listDailyMenuRows(today)).thenReturn(List.of(kungPao, salad, salmon));
        when(menuRepo.listAllAllergens()).thenReturn(List.of(allergen(1, "Peanuts"), allergen(2, "Dairy")));
        when(menuRepo.listAllOptionGroups()).thenReturn(List.of());
        when(menuRepo.listAllOptions()).thenReturn(List.of());
    }

    private DishAllergenDO allergen(long dishId, String allergen) {
        DishAllergenDO a = new DishAllergenDO();
        a.setDishId(dishId);
        a.setAllergen(allergen);
        return a;
    }

    @Test
    void multiCategoryFilterReturnsMatchingUnion() {
        MenuResponse response = menuService.getDailyMenu(today, List.of("Chinese", "Japanese"), null, false, 1L);
        assertEquals(2, response.items().size());
        assertTrue(response.items().stream().anyMatch(i -> i.name().equals("Kung Pao Chicken")));
        assertTrue(response.items().stream().anyMatch(i -> i.name().equals("Salmon Sashimi Set")));
    }

    @Test
    void keywordMatchesNameOrDescription() {
        MenuResponse byDescription = menuService.getDailyMenu(today, null, "peanuts", false, 1L);
        assertEquals(1, byDescription.items().size());
        assertEquals("Kung Pao Chicken", byDescription.items().get(0).name());

        MenuResponse byName = menuService.getDailyMenu(today, null, "salmon", false, 1L);
        assertEquals(1, byName.items().size());
    }

    @Test
    void soldOutFlagIsSetFromRemainingStock() {
        MenuResponse response = menuService.getDailyMenu(today, null, null, false, 1L);
        MenuItemDTO salad = response.items().stream().filter(i -> i.id() == 2L).findFirst().orElseThrow();
        assertTrue(salad.soldOut());
        MenuItemDTO kungPao = response.items().stream().filter(i -> i.id() == 1L).findFirst().orElseThrow();
        assertFalse(kungPao.soldOut());
    }

    @Test
    void lowStockFlagSetForOneToThree() {
        when(menuRepo.listDailyMenuRows(today)).thenReturn(List.of(
                row(10, "Three Left", "Low stock", "10.00", "Chinese", 3),
                row(11, "One Left", "Low stock", "11.00", "Chinese", 1),
                row(12, "Four Left", "Normal", "12.00", "Chinese", 4),
                row(13, "Sold Out", "None", "13.00", "Chinese", 0)));
        MenuResponse response = menuService.getDailyMenu(today, null, null, false, 1L);

        MenuItemDTO three = response.items().stream().filter(i -> i.id() == 10L).findFirst().orElseThrow();
        assertTrue(three.lowStock());
        assertFalse(three.soldOut());

        MenuItemDTO one = response.items().stream().filter(i -> i.id() == 11L).findFirst().orElseThrow();
        assertTrue(one.lowStock());

        MenuItemDTO four = response.items().stream().filter(i -> i.id() == 12L).findFirst().orElseThrow();
        assertFalse(four.lowStock());

        MenuItemDTO soldOut = response.items().stream().filter(i -> i.id() == 13L).findFirst().orElseThrow();
        assertTrue(soldOut.soldOut());
        assertFalse(soldOut.lowStock());
    }

    @Test
    void keywordOverFiftyCharsIsRejected() {
        String longKeyword = "a".repeat(51);
        assertThrows(BusinessException.class,
                () -> menuService.getDailyMenu(today, null, longKeyword, false, 1L));
    }

    @Test
    void menuIsCachedAndEvicted() {
        menuService.getDailyMenu(today, null, null, false, 1L);
        menuService.getDailyMenu(today, List.of("Chinese"), null, false, 1L);
        verify(menuRepo, times(1)).listDailyMenuRows(today);
        menuService.evictMenuCache();
        menuService.getDailyMenu(today, null, null, false, 1L);
        verify(menuRepo, times(2)).listDailyMenuRows(today);
    }

    @Test
    void recommendationSortsMatchingDishesFirst() {
        PreferenceDO pref = new PreferenceDO();
        pref.setPreferredCuisines("Japanese");
        pref.setSpicePreference("Medium");
        when(preferenceService.getDO(1L)).thenReturn(pref);
        MenuResponse response = menuService.getDailyMenu(today, null, null, true, 1L);
        assertEquals("Salmon Sashimi Set", response.items().get(0).name());
        assertNotNull(response.items().get(0).recommendationReason());
        assertTrue(response.items().get(0).recommendationReason().contains("Japanese"));
    }

    @Test
    void dishDetailIncludesOptionGroupsAndPrice() {
        var dish = new com.webox.menu.model.DishDO();
        dish.setId(4L);
        dish.setName("Tomato Pasta");
        dish.setDescription("Pasta");
        dish.setPrice(new BigDecimal("26.50"));
        dish.setCategory("Western");
        dish.setProtein("None");
        dish.setSpiceLevel("None");
        dish.setImageUrl("/pasta.jpg");
        dish.setOnShelf(true);
        when(menuRepo.findDishById(4L)).thenReturn(dish);
        when(menuRepo.listAllergensByDishId(4L)).thenReturn(List.of("Gluten"));
        DishOptionGroupDO group = new DishOptionGroupDO();
        group.setId(2L);
        group.setDishId(4L);
        group.setName("Pasta Type");
        group.setRequired(true);
        group.setSortOrder(1);
        when(menuRepo.listGroupsByDishId(4L)).thenReturn(List.of(group));
        DishOptionDO option = new DishOptionDO();
        option.setId(4L);
        option.setGroupId(2L);
        option.setName("Spaghetti");
        option.setPriceDelta(new BigDecimal("0.00"));
        option.setSortOrder(1);
        when(menuRepo.listOptionsByDishId(4L)).thenReturn(List.of(option));

        var detail = menuService.getDishDetail(4L);
        assertEquals("26.50", detail.price());
        assertEquals(List.of("Gluten"), detail.allergens());
        assertEquals(1, detail.optionGroups().size());
        assertTrue(detail.optionGroups().get(0).required());
        assertEquals("Spaghetti", detail.optionGroups().get(0).options().get(0).name());
    }
}
