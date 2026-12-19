package com.webox.menu.service;

import com.webox.common.constant.StockRules;
import com.webox.common.enums.Category;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.common.util.MoneyUtils;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishAllergenDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishDetailDTO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import com.webox.menu.model.MenuItemDTO;
import com.webox.menu.model.MenuResponse;
import com.webox.menu.model.OptionDTO;
import com.webox.menu.model.OptionGroupDTO;
import com.webox.menu.model.Recommendation;
import com.webox.menu.model.StockSnapshotDTO;
import com.webox.menu.model.StockSnapshotItemDTO;
import com.webox.menu.repo.MenuRepo;
import com.webox.preference.model.PreferenceDO;
import com.webox.preference.service.PreferenceService;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MenuService {
    private final MenuRepo menuRepo;
    private final MenuCache menuCache;
    private final RecommendationService recommendationService;
    private final PreferenceService preferenceService;
    private final Clock clock;

    public MenuService(MenuRepo menuRepo, MenuCache menuCache, RecommendationService recommendationService,
                       PreferenceService preferenceService, Clock clock) {
        this.menuRepo = menuRepo;
        this.menuCache = menuCache;
        this.recommendationService = recommendationService;
        this.preferenceService = preferenceService;
        this.clock = clock;
    }

    public MenuResponse getDailyMenu(LocalDate date, List<String> categories, String keyword, boolean recommended, Long userId) {
        LocalDate effectiveDate = date == null ? LocalDate.now(clock) : date;
        if (keyword != null && keyword.length() > 50) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Search keyword must be at most 50 characters");
        }
        Set<String> categoryFilter = new LinkedHashSet<>();
        if (categories != null) {
            for (String c : categories) {
                if (c != null && !c.isBlank()) {
                    categoryFilter.add(Category.fromValue(c).getValue());
                }
            }
        }
        List<MenuItemDTO> baseItems = loadMenuItems(effectiveDate);
        String kw = keyword == null ? null : keyword.trim().toLowerCase();
        List<MenuItemDTO> filtered = new ArrayList<>();
        for (MenuItemDTO item : baseItems) {
            if (!categoryFilter.isEmpty() && !categoryFilter.contains(item.category())) {
                continue;
            }
            if (kw != null && !kw.isEmpty()) {
                boolean matchesName = item.name() != null && item.name().toLowerCase().contains(kw);
                boolean matchesDesc = item.description() != null && item.description().toLowerCase().contains(kw);
                if (!matchesName && !matchesDesc) {
                    continue;
                }
            }
            filtered.add(item);
        }
        if (recommended && userId != null) {
            PreferenceDO pref = preferenceService.getDO(userId);
            List<ScoredItem> scored = new ArrayList<>();
            for (int i = 0; i < filtered.size(); i++) {
                MenuItemDTO item = filtered.get(i);
                DishDO dish = new DishDO();
                dish.setId(item.id());
                dish.setName(item.name());
                dish.setCategory(item.category());
                dish.setSpiceLevel(item.spiceLevel());
                dish.setPrice(new java.math.BigDecimal(item.price()));
                Recommendation rec = recommendationService.evaluate(dish, pref);
                scored.add(new ScoredItem(item.withRecommendation(rec.score(), rec.reason()), rec.score(), i));
            }
            scored.sort(Comparator.comparingInt(ScoredItem::score).reversed().thenComparingInt(ScoredItem::index));
            filtered = scored.stream().map(ScoredItem::item).toList();
        }
        return new MenuResponse(effectiveDate, filtered);
    }

    public StockSnapshotDTO getStockSnapshot(LocalDate date) {
        LocalDate effectiveDate = date == null ? LocalDate.now(clock) : date;
        List<StockSnapshotItemDTO> items = new ArrayList<>();
        for (DailyMenuRowDO row : menuRepo.listDailyMenuRows(effectiveDate)) {
            Integer remaining = row.getRemainingStock();
            items.add(new StockSnapshotItemDTO(row.getDishId(), remaining,
                    StockRules.isLowStock(remaining), StockRules.isSoldOut(remaining)));
        }
        return new StockSnapshotDTO(effectiveDate, List.copyOf(items));
    }

    public DishDetailDTO getDishDetail(Long dishId) {
        DishDO dish = menuRepo.findDishById(dishId);
        if (dish == null || !Boolean.TRUE.equals(dish.getOnShelf())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Dish not found");
        }
        List<String> allergens = menuRepo.listAllergensByDishId(dishId);
        List<OptionGroupDTO> groups = buildOptionGroups(
                menuRepo.listGroupsByDishId(dishId),
                menuRepo.listOptionsByDishId(dishId));
        DailyMenuRowDO todayRow = menuRepo.findDailyMenuRow(LocalDate.now(clock), dishId);
        Integer remaining = todayRow == null ? null : todayRow.getRemainingStock();
        boolean soldOut = remaining != null && remaining <= 0;
        return new DishDetailDTO(dish.getId(), dish.getName(), dish.getDescription(), MoneyUtils.format(dish.getPrice()),
                dish.getCategory(), dish.getProtein(), dish.getSpiceLevel(), allergens, dish.getImageUrl(),
                Boolean.TRUE.equals(dish.getOnShelf()), remaining, soldOut, groups);
    }

    @SuppressWarnings("unchecked")
    private List<MenuItemDTO> loadMenuItems(LocalDate date) {
        String cacheKey = "menu:date:" + date;
        List<MenuItemDTO> cached = menuCache.get(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }
        List<DailyMenuRowDO> rows = menuRepo.listDailyMenuRows(date);
        Map<Long, List<String>> allergensByDish = new HashMap<>();
        for (DishAllergenDO a : menuRepo.listAllAllergens()) {
            allergensByDish.computeIfAbsent(a.getDishId(), k -> new ArrayList<>()).add(a.getAllergen());
        }
        Map<Long, List<DishOptionGroupDO>> groupsByDish = new HashMap<>();
        for (DishOptionGroupDO g : menuRepo.listAllOptionGroups()) {
            groupsByDish.computeIfAbsent(g.getDishId(), k -> new ArrayList<>()).add(g);
        }
        Map<Long, List<DishOptionDO>> optionsByGroup = new HashMap<>();
        for (DishOptionDO o : menuRepo.listAllOptions()) {
            optionsByGroup.computeIfAbsent(o.getGroupId(), k -> new ArrayList<>()).add(o);
        }
        List<MenuItemDTO> items = new ArrayList<>();
        for (DailyMenuRowDO row : rows) {
            List<OptionGroupDTO> groups = buildOptionGroups(
                    groupsByDish.getOrDefault(row.getDishId(), List.of()),
                    flatten(optionsByGroup));
            boolean soldOut = StockRules.isSoldOut(row.getRemainingStock());
            boolean lowStock = StockRules.isLowStock(row.getRemainingStock());
            items.add(new MenuItemDTO(
                    row.getDishId(), row.getDishName(), row.getDishDescription(), MoneyUtils.format(row.getPrice()),
                    row.getCategory(), row.getProtein(), row.getSpiceLevel(),
                    allergensByDish.getOrDefault(row.getDishId(), List.of()),
                    row.getImageUrl(), row.getRemainingStock(), soldOut, lowStock, groups, null, null));
        }
        List<MenuItemDTO> immutable = List.copyOf(items);
        menuCache.put(cacheKey, immutable);
        return immutable;
    }

    private List<DishOptionDO> flatten(Map<Long, List<DishOptionDO>> optionsByGroup) {
        List<DishOptionDO> all = new ArrayList<>();
        optionsByGroup.values().forEach(all::addAll);
        return all;
    }

    private List<OptionGroupDTO> buildOptionGroups(List<DishOptionGroupDO> groups, List<DishOptionDO> options) {
        List<OptionGroupDTO> result = new ArrayList<>();
        for (DishOptionGroupDO group : groups) {
            List<OptionDTO> groupOptions = options.stream()
                    .filter(o -> group.getId().equals(o.getGroupId()))
                    .map(o -> new OptionDTO(o.getId(), o.getName(), MoneyUtils.format(o.getPriceDelta())))
                    .toList();
            result.add(new OptionGroupDTO(group.getId(), group.getName(), Boolean.TRUE.equals(group.getRequired()), groupOptions));
        }
        return result;
    }

    public void evictMenuCache() {
        menuCache.evictAll();
    }

    private record ScoredItem(MenuItemDTO item, int score, int index) {
    }
}
