package com.webox.admin.service;

import com.webox.admin.model.AdminDailyMenuDTO;
import com.webox.admin.model.AdminDailyMenuItemDTO;
import com.webox.admin.model.AdminDishDTO;
import com.webox.admin.model.DailyMenuItemRequest;
import com.webox.admin.model.DashboardDTO;
import com.webox.admin.model.DishSaveRequest;
import com.webox.admin.model.LowStockDishDTO;
import com.webox.admin.model.MealDistributionDTO;
import com.webox.admin.model.OptionGroupRequest;
import com.webox.admin.model.OptionRequest;
import com.webox.admin.model.SetDailyMenuRequest;
import com.webox.admin.model.TodayOverviewDTO;
import com.webox.admin.model.TopDishDTO;
import com.webox.admin.model.TrendPointDTO;
import com.webox.common.constant.StockRules;
import com.webox.common.enums.Allergen;
import com.webox.common.enums.Category;
import com.webox.common.enums.OrderStatus;
import com.webox.common.enums.SpiceLevel;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.common.util.MoneyUtils;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import com.webox.menu.model.OptionDTO;
import com.webox.menu.model.OptionGroupDTO;
import com.webox.menu.repo.MenuRepo;
import com.webox.menu.service.MenuCache;
import com.webox.menu.service.StockEventPublisher;
import com.webox.order.model.DailyStatDO;
import com.webox.order.model.MealPeriodCountDO;
import com.webox.order.model.OrderBO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.StatusCountDO;
import com.webox.order.model.TopDishDO;
import com.webox.order.repo.OrderRepo;
import com.webox.order.service.OrderService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminService {
    private static final Set<String> ALLOWED_IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final MenuRepo menuRepo;
    private final OrderRepo orderRepo;
    private final OrderService orderService;
    private final MenuCache menuCache;
    private final StockEventPublisher stockEventPublisher;
    private final Clock clock;
    private final String uploadDir;

    public AdminService(MenuRepo menuRepo, OrderRepo orderRepo, OrderService orderService, MenuCache menuCache,
                        StockEventPublisher stockEventPublisher, Clock clock,
                        @Value("${webox.upload-dir:./uploads}") String uploadDir) {
        this.menuRepo = menuRepo;
        this.orderRepo = orderRepo;
        this.orderService = orderService;
        this.menuCache = menuCache;
        this.stockEventPublisher = stockEventPublisher;
        this.clock = clock;
        this.uploadDir = uploadDir;
    }

    public List<AdminDishDTO> listDishes(String keyword, String category) {
        if (keyword != null && keyword.length() > 50) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Search keyword must be at most 50 characters");
        }
        String normalizedCategory = category == null || category.isBlank() ? null : Category.fromValue(category).getValue();
        List<DishDO> dishes = menuRepo.listAllAdmin(keyword == null ? null : keyword.trim(), normalizedCategory);
        List<AdminDishDTO> result = new ArrayList<>();
        for (DishDO dish : dishes) {
            result.add(toAdminDish(dish));
        }
        return result;
    }

    @Transactional
    public AdminDishDTO createDish(DishSaveRequest request) {
        ValidatedDish validated = validateDish(request);
        LocalDateTime now = LocalDateTime.now(clock);
        DishDO dish = new DishDO();
        dish.setName(validated.name());
        dish.setDescription(validated.description());
        dish.setPrice(validated.price());
        dish.setCategory(validated.category());
        dish.setProtein(validated.protein());
        dish.setSpiceLevel(validated.spiceLevel());
        dish.setImageUrl(validated.imageUrl());
        dish.setOnShelf(validated.onShelf());
        dish.setCreatedAt(now);
        dish.setUpdatedAt(now);
        menuRepo.insertDish(dish);
        menuRepo.replaceAllergens(dish.getId(), validated.allergens());
        menuRepo.replaceOptionGroups(dish.getId(), validated.groups(), validated.optionsByGroup());
        notifyStockChanged(LocalDate.now(clock));
        return toAdminDish(menuRepo.findDishById(dish.getId()));
    }

    @Transactional
    public AdminDishDTO updateDish(Long id, DishSaveRequest request) {
        DishDO existing = menuRepo.findDishById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Dish not found");
        }
        ValidatedDish validated = validateDish(request);
        existing.setName(validated.name());
        existing.setDescription(validated.description());
        existing.setPrice(validated.price());
        existing.setCategory(validated.category());
        existing.setProtein(validated.protein());
        existing.setSpiceLevel(validated.spiceLevel());
        existing.setImageUrl(validated.imageUrl());
        existing.setOnShelf(validated.onShelf());
        existing.setUpdatedAt(LocalDateTime.now(clock));
        menuRepo.updateDish(existing);
        menuRepo.replaceAllergens(id, validated.allergens());
        menuRepo.replaceOptionGroups(id, validated.groups(), validated.optionsByGroup());
        notifyStockChanged(LocalDate.now(clock));
        return toAdminDish(menuRepo.findDishById(id));
    }

    public AdminDishDTO setOnShelf(Long id, boolean onShelf) {
        DishDO existing = menuRepo.findDishById(id);
        if (existing == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Dish not found");
        }
        menuRepo.updateOnShelf(id, onShelf);
        notifyStockChanged(LocalDate.now(clock));
        return toAdminDish(menuRepo.findDishById(id));
    }

    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Image file is required");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot < 0 ? "" : original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!ALLOWED_IMAGE_EXTENSIONS.contains(ext)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Only jpg, jpeg, png, and webp images are allowed");
        }
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path dir = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            file.transferTo(dir.resolve(filename).toFile());
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to save image");
        }
        return "/uploads/" + filename;
    }

    public AdminDailyMenuDTO getDailyMenu(LocalDate date) {
        LocalDate effectiveDate = date == null ? LocalDate.now(clock) : date;
        List<AdminDailyMenuItemDTO> items = menuRepo.listDailyMenuRowsByDate(effectiveDate).stream()
                .map(r -> new AdminDailyMenuItemDTO(r.getDishId(), r.getDishName(), MoneyUtils.format(r.getPrice()),
                        Boolean.TRUE.equals(r.getOnShelf()), r.getTotalStock(), r.getRemainingStock()))
                .toList();
        return new AdminDailyMenuDTO(effectiveDate, items);
    }

    @Transactional
    public AdminDailyMenuDTO setDailyMenu(SetDailyMenuRequest request) {
        if (request == null || request.date() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Menu date is required");
        }
        List<DailyMenuItemRequest> items = request.items() == null ? List.of() : request.items();
        Set<Long> requestedDishIds = new HashSet<>();
        for (DailyMenuItemRequest item : items) {
            if (item.dishId() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Dish is required");
            }
            if (item.quantity() == null || item.quantity() < 0) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Supply quantity must not be negative");
            }
            DishDO dish = menuRepo.findDishById(item.dishId());
            if (dish == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "Dish not found");
            }
            requestedDishIds.add(item.dishId());
        }
        for (DailyMenuRowDO existing : menuRepo.listDailyMenuRowsByDate(request.date())) {
            if (!requestedDishIds.contains(existing.getDishId())) {
                menuRepo.deleteDailyMenuById(existing.getId());
            }
        }
        for (DailyMenuItemRequest item : items) {
            menuRepo.upsertDailyMenu(request.date(), item.dishId(), item.quantity());
        }
        notifyStockChanged(request.date());
        return getDailyMenu(request.date());
    }

    public List<OrderBO> listOrders(String status, LocalDate date) {
        String normalizedStatus = status == null || status.isBlank() ? null : OrderStatus.fromValue(status).getValue();
        List<OrderDO> orders = orderRepo.listAdmin(normalizedStatus, date);
        List<OrderBO> result = new ArrayList<>();
        for (OrderDO order : orders) {
            result.add(orderService.toBO(order, orderRepo.listItemsByOrderId(order.getId())));
        }
        return result;
    }

    @Transactional
    public OrderBO updateOrderStatus(Long id, String newStatusValue) {
        OrderDO order = orderRepo.findById(id);
        if (order == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Order not found");
        }
        OrderStatus current = OrderStatus.fromValue(order.getStatus());
        OrderStatus next = OrderStatus.fromValue(newStatusValue);
        boolean allowed = switch (current) {
            case PENDING -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.COMPLETED || next == OrderStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS,
                    "Cannot change order from " + current.getValue() + " to " + next.getValue());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!orderRepo.updateStatusIfCurrent(id, current.getValue(), next.getValue(), now)) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS,
                    "Order status was changed by another request, please refresh");
        }
        order.setStatus(next.getValue());
        order.setUpdatedAt(now);
        List<OrderItemDO> items = orderRepo.listItemsByOrderId(id);
        if (next == OrderStatus.CANCELLED) {
            for (OrderItemDO item : items) {
                menuRepo.restoreStock(order.getDeliveryDate(), item.getDishId(), item.getQuantity());
            }
            notifyStockChanged(order.getDeliveryDate());
        }
        return orderService.toBO(order, items);
    }

    private void notifyStockChanged(LocalDate date) {
        runAfterCommit(() -> {
            menuCache.evictAll();
            stockEventPublisher.publishSnapshot(date);
        });
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    public DashboardDTO dashboard() {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime todayEnd = today.plusDays(1).atStartOfDay();

        long totalOrders = orderRepo.countOrdersBetween(todayStart, todayEnd);
        String totalRevenue = MoneyUtils.format(orderRepo.sumRevenueBetween(todayStart, todayEnd));
        Map<String, Long> statusCounts = new HashMap<>();
        List<StatusCountDO> statusList = orderRepo.countByStatusBetween(todayStart, todayEnd);
        if (statusList != null) {
            for (StatusCountDO sc : statusList) {
                statusCounts.put(sc.getStatus(), sc.getCount() == null ? 0L : sc.getCount());
            }
        }
        long pending = statusCounts.getOrDefault(OrderStatus.PENDING.getValue(), 0L)
                + statusCounts.getOrDefault(OrderStatus.CONFIRMED.getValue(), 0L);
        long completed = statusCounts.getOrDefault(OrderStatus.COMPLETED.getValue(), 0L);
        long cancelled = statusCounts.getOrDefault(OrderStatus.CANCELLED.getValue(), 0L);
        TodayOverviewDTO overview = new TodayOverviewDTO(totalOrders, totalRevenue, completed, pending, cancelled);

        List<TopDishDTO> topDishes = new ArrayList<>();
        List<TopDishDO> topList = orderRepo.topDishes();
        if (topList != null) {
            for (TopDishDO td : topList) {
                topDishes.add(new TopDishDTO(td.getName(), td.getQuantity() == null ? 0L : td.getQuantity(),
                        MoneyUtils.format(td.getRevenue())));
            }
        }

        long lunch = 0L;
        long dinner = 0L;
        List<MealPeriodCountDO> mealList = orderRepo.countByMealPeriodBetween(todayStart, todayEnd);
        if (mealList != null) {
            for (MealPeriodCountDO mc : mealList) {
                long count = mc.getCount() == null ? 0L : mc.getCount();
                if ("Lunch".equalsIgnoreCase(mc.getMealPeriod())) {
                    lunch += count;
                } else if ("Dinner".equalsIgnoreCase(mc.getMealPeriod())) {
                    dinner += count;
                }
            }
        }

        Map<LocalDate, DailyStatDO> statsByDate = new HashMap<>();
        LocalDate trendStartDate = today.minusDays(6);
        List<DailyStatDO> statsList = orderRepo.dailyStatsBetween(trendStartDate.atStartOfDay(), todayEnd);
        if (statsList != null) {
            for (DailyStatDO ds : statsList) {
                if (ds.getStatDate() != null) {
                    statsByDate.put(ds.getStatDate(), ds);
                }
            }
        }
        List<TrendPointDTO> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate date = today.minusDays(i);
            DailyStatDO ds = statsByDate.get(date);
            long orderCount = ds == null || ds.getOrderCount() == null ? 0L : ds.getOrderCount();
            BigDecimal revenue = ds == null || ds.getRevenue() == null ? BigDecimal.ZERO : ds.getRevenue();
            trend.add(new TrendPointDTO(date.toString(), orderCount, MoneyUtils.format(revenue)));
        }

        List<LowStockDishDTO> lowStockDishes = new ArrayList<>();
        List<DailyMenuRowDO> lowStockRows = menuRepo.listLowStockRows(today, StockRules.LOW_STOCK_THRESHOLD);
        if (lowStockRows != null) {
            for (DailyMenuRowDO row : lowStockRows) {
                int remaining = row.getRemainingStock() == null ? 0 : row.getRemainingStock();
                int totalStock = row.getTotalStock() == null ? 0 : row.getTotalStock();
                lowStockDishes.add(new LowStockDishDTO(row.getDishId(), row.getDishName(), remaining, totalStock,
                        StockRules.isSoldOut(remaining)));
            }
        }

        return new DashboardDTO(today.toString(), overview, topDishes,
                new MealDistributionDTO(lunch, dinner), trend, lowStockDishes);
    }

    private AdminDishDTO toAdminDish(DishDO dish) {
        List<String> allergens = menuRepo.listAllergensByDishId(dish.getId());
        List<DishOptionGroupDO> groups = menuRepo.listGroupsByDishId(dish.getId());
        List<DishOptionDO> options = menuRepo.listOptionsByDishId(dish.getId());
        List<OptionGroupDTO> groupDTOs = new ArrayList<>();
        for (DishOptionGroupDO group : groups) {
            List<OptionDTO> optionDTOs = options.stream()
                    .filter(o -> group.getId().equals(o.getGroupId()))
                    .map(o -> new OptionDTO(o.getId(), o.getName(), MoneyUtils.format(o.getPriceDelta())))
                    .toList();
            groupDTOs.add(new OptionGroupDTO(group.getId(), group.getName(),
                    Boolean.TRUE.equals(group.getRequired()), optionDTOs));
        }
        return new AdminDishDTO(dish.getId(), dish.getName(), dish.getDescription(), MoneyUtils.format(dish.getPrice()),
                dish.getCategory(), dish.getProtein(), dish.getSpiceLevel(), dish.getImageUrl(),
                Boolean.TRUE.equals(dish.getOnShelf()), allergens, groupDTOs);
    }

    private ValidatedDish validateDish(DishSaveRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Dish data is required");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Name is required and must be at most 100 characters");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.isEmpty() || description.length() > 500) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Description is required and must be at most 500 characters");
        }
        if (request.price() == null || request.price().signum() < 0) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "A valid non-negative price is required");
        }
        BigDecimal price = MoneyUtils.scale(request.price());
        String category = Category.fromValue(request.category()).getValue();
        String spiceLevel = SpiceLevel.fromValue(request.spiceLevel()).getValue();
        String protein = request.protein() == null ? null : request.protein().trim();
        if (protein != null && protein.length() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Protein must be at most 100 characters");
        }
        String imageUrl = request.imageUrl() == null ? null : request.imageUrl().trim();
        if (imageUrl != null && imageUrl.length() > 300) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Image URL must be at most 300 characters");
        }
        boolean onShelf = request.onShelf() == null || request.onShelf();

        Set<String> allergens = new LinkedHashSet<>();
        if (request.allergens() != null) {
            for (String a : request.allergens()) {
                allergens.add(Allergen.fromValue(a).getValue());
            }
        }

        List<DishOptionGroupDO> groups = new ArrayList<>();
        Map<DishOptionGroupDO, List<DishOptionDO>> optionsByGroup = new LinkedHashMap<>();
        List<OptionGroupRequest> groupRequests = request.optionGroups() == null ? List.of() : request.optionGroups();
        int groupOrder = 1;
        for (OptionGroupRequest gr : groupRequests) {
            if (gr == null || gr.name() == null || gr.name().isBlank() || gr.name().length() > 100) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Option group name is required");
            }
            if (gr.options() == null || gr.options().isEmpty()) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Option group must contain at least one option");
            }
            DishOptionGroupDO groupDO = new DishOptionGroupDO();
            groupDO.setName(gr.name().trim());
            groupDO.setRequired(Boolean.TRUE.equals(gr.required()));
            groupDO.setSortOrder(groupOrder++);
            List<DishOptionDO> optionDOs = new ArrayList<>();
            int optionOrder = 1;
            for (OptionRequest or : gr.options()) {
                if (or == null || or.name() == null || or.name().isBlank() || or.name().length() > 100) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Option name is required");
                }
                BigDecimal delta = or.priceDelta() == null ? BigDecimal.ZERO : or.priceDelta();
                if (delta.signum() < 0) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Option price cannot be negative");
                }
                DishOptionDO optionDO = new DishOptionDO();
                optionDO.setName(or.name().trim());
                optionDO.setPriceDelta(MoneyUtils.scale(delta));
                optionDO.setSortOrder(optionOrder++);
                optionDOs.add(optionDO);
            }
            groups.add(groupDO);
            optionsByGroup.put(groupDO, optionDOs);
        }
        return new ValidatedDish(name, description, price, category, protein, spiceLevel, imageUrl, onShelf,
                new ArrayList<>(allergens), groups, optionsByGroup);
    }

    private record ValidatedDish(
            String name, String description, BigDecimal price, String category, String protein,
            String spiceLevel, String imageUrl, boolean onShelf, List<String> allergens,
            List<DishOptionGroupDO> groups, Map<DishOptionGroupDO, List<DishOptionDO>> optionsByGroup
    ) {
    }
}
