package com.webox.order.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.webox.common.enums.OrderStatus;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.common.exception.InsufficientStockException;
import com.webox.common.util.MoneyUtils;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import com.webox.menu.repo.MenuRepo;
import com.webox.menu.service.MenuCache;
import com.webox.menu.service.StockEventPublisher;
import com.webox.order.model.CheckoutInfoDTO;
import com.webox.order.model.CreateOrderRequest;
import com.webox.order.model.OrderBO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemBO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.OrderItemRequest;
import com.webox.order.model.ResolvedMeal;
import com.webox.order.model.SelectedOptionDTO;
import com.webox.order.model.StockShortageDTO;
import com.webox.order.repo.OrderRepo;
import com.webox.preference.model.PreferenceDTO;
import com.webox.preference.service.PreferenceService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class OrderService {
    private static final int MAX_PORTIONS_PER_ORDER = 5;

    private final OrderRepo orderRepo;
    private final MenuRepo menuRepo;
    private final PreferenceService preferenceService;
    private final MenuCache menuCache;
    private final StockEventPublisher stockEventPublisher;
    private final CutoffPolicy cutoffPolicy;
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public OrderService(OrderRepo orderRepo, MenuRepo menuRepo, PreferenceService preferenceService,
                        MenuCache menuCache, StockEventPublisher stockEventPublisher,
                        CutoffPolicy cutoffPolicy, Clock clock, ObjectMapper objectMapper) {
        this.orderRepo = orderRepo;
        this.menuRepo = menuRepo;
        this.preferenceService = preferenceService;
        this.menuCache = menuCache;
        this.stockEventPublisher = stockEventPublisher;
        this.cutoffPolicy = cutoffPolicy;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    public CheckoutInfoDTO getCheckoutInfo(Long userId, LocalDate date, String mealPeriod) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate selectedDate = date == null ? now.toLocalDate() : date;
        String selectedMeal = mealPeriod == null || mealPeriod.isBlank() ? "Lunch" : mealPeriod;
        ResolvedMeal resolved = cutoffPolicy.resolve(selectedDate, selectedMeal, now);
        boolean switched = !resolved.date().equals(selectedDate)
                || !resolved.mealPeriod().equalsIgnoreCase(normalizeMeal(selectedMeal));
        OrderDO active = orderRepo.findActiveOrder(userId, resolved.date(), resolved.mealPeriod());
        CheckoutInfoDTO.ExistingOrder existing = active == null ? null
                : new CheckoutInfoDTO.ExistingOrder(active.getId(), active.getOrderNo(), active.getStatus());
        PreferenceDTO pref = preferenceService.get(userId);
        return new CheckoutInfoDTO(
                resolved.date(),
                resolved.mealPeriod(),
                switched,
                existing,
                orderRepo.listAddresses(userId),
                pref.budgetMin(),
                pref.budgetMax(),
                now.toString()
        );
    }

    @Transactional
    public OrderBO createOrder(Long userId, CreateOrderRequest request) {
        validateRequest(request);
        LocalDateTime now = LocalDateTime.now(clock);
        String idempotencyKey = request.idempotencyKey().trim();

        orderRepo.lockUser(userId);

        OrderDO existing = orderRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (existing != null) {
            return toBO(existing, orderRepo.listItemsByOrderId(existing.getId()));
        }

        LocalDate requestedDate = request.deliveryDate() == null ? now.toLocalDate() : request.deliveryDate();
        ResolvedMeal resolved = cutoffPolicy.resolve(requestedDate, request.mealPeriod(), now);

        int totalQuantity = request.items().stream().mapToInt(i -> i.quantity()).sum();
        if (totalQuantity > MAX_PORTIONS_PER_ORDER) {
            throw new BusinessException(ErrorCode.ORDER_QUANTITY_LIMIT,
                    "An order can contain at most 5 meal portions");
        }

        OrderDO active = orderRepo.findActiveOrder(userId, resolved.date(), resolved.mealPeriod());
        if (active != null) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_EXISTS,
                    "You already have an active order for this meal period: " + active.getOrderNo());
        }

        BigDecimal orderTotal = BigDecimal.ZERO;
        List<OrderItemDO> itemDOs = new ArrayList<>();
        Map<Long, String> dishNames = new HashMap<>();
        for (OrderItemRequest item : request.items()) {
            if (item.quantity() == null || item.quantity() < 1 || item.quantity() > MAX_PORTIONS_PER_ORDER) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Quantity must be between 1 and 5");
            }
            DishDO dish = menuRepo.findDishById(item.dishId());
            if (dish == null || !Boolean.TRUE.equals(dish.getOnShelf())) {
                throw new BusinessException(ErrorCode.DISH_UNAVAILABLE, "Dish is unavailable");
            }
            dishNames.put(dish.getId(), dish.getName());
            DailyMenuRowDO menuRow = menuRepo.findDailyMenuRow(resolved.date(), dish.getId());
            if (menuRow == null) {
                throw new BusinessException(ErrorCode.DISH_UNAVAILABLE,
                        "Dish is not available on the selected date");
            }
            List<DishOptionGroupDO> groups = menuRepo.listGroupsByDishId(dish.getId());
            List<DishOptionDO> dishOptions = menuRepo.listOptionsByDishId(dish.getId());
            Map<Long, DishOptionDO> optionById = new LinkedHashMap<>();
            for (DishOptionDO option : dishOptions) {
                optionById.put(option.getId(), option);
            }
            Set<Long> selectedOptionIds = item.optionIds() == null ? Set.of() : new HashSet<>(item.optionIds());
            for (Long optionId : selectedOptionIds) {
                if (optionId == null || !optionById.containsKey(optionId)) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid option selected for " + dish.getName());
                }
            }
            for (DishOptionGroupDO group : groups) {
                if (Boolean.TRUE.equals(group.getRequired())) {
                    boolean hasSelection = optionById.values().stream()
                            .anyMatch(o -> o.getGroupId().equals(group.getId()) && selectedOptionIds.contains(o.getId()));
                    if (!hasSelection) {
                        throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                                "Please select a required option: " + group.getName() + " for " + dish.getName());
                    }
                }
            }
            BigDecimal optionsPrice = BigDecimal.ZERO;
            List<SelectedOptionDTO> selectedOptions = new ArrayList<>();
            for (DishOptionDO option : dishOptions) {
                if (selectedOptionIds.contains(option.getId())) {
                    optionsPrice = optionsPrice.add(MoneyUtils.scale(option.getPriceDelta()));
                    selectedOptions.add(new SelectedOptionDTO(option.getId(), option.getName(),
                            MoneyUtils.format(option.getPriceDelta())));
                }
            }
            optionsPrice = MoneyUtils.scale(optionsPrice);
            BigDecimal unitPrice = MoneyUtils.scale(dish.getPrice().add(optionsPrice));
            BigDecimal subtotal = MoneyUtils.multiply(unitPrice, item.quantity());
            orderTotal = orderTotal.add(subtotal);

            OrderItemDO itemDO = new OrderItemDO();
            itemDO.setDishId(dish.getId());
            itemDO.setDishName(dish.getName());
            itemDO.setImageUrl(dish.getImageUrl());
            itemDO.setUnitPrice(unitPrice);
            itemDO.setOptionsPrice(optionsPrice);
            itemDO.setOptionsJson(writeOptions(selectedOptions));
            itemDO.setQuantity(item.quantity());
            itemDO.setSubtotal(subtotal);
            itemDOs.add(itemDO);
        }

        Map<Long, Integer> demandByDish = new TreeMap<>();
        for (OrderItemDO itemDO : itemDOs) {
            demandByDish.merge(itemDO.getDishId(), itemDO.getQuantity(), Integer::sum);
        }
        List<DailyMenuRowDO> lockedRows = menuRepo.lockDailyMenuRows(resolved.date(), new ArrayList<>(demandByDish.keySet()));
        Map<Long, DailyMenuRowDO> lockedByDish = new HashMap<>();
        for (DailyMenuRowDO row : lockedRows) {
            lockedByDish.put(row.getDishId(), row);
        }
        List<StockShortageDTO> shortages = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : demandByDish.entrySet()) {
            Long dishId = entry.getKey();
            int requested = entry.getValue();
            DailyMenuRowDO row = lockedByDish.get(dishId);
            int remaining = row == null || row.getRemainingStock() == null ? 0 : row.getRemainingStock();
            if (remaining < requested) {
                shortages.add(new StockShortageDTO(dishId, dishNames.get(dishId), requested, remaining));
            }
        }
        if (!shortages.isEmpty()) {
            throw new InsufficientStockException(shortages);
        }
        for (Map.Entry<Long, Integer> entry : demandByDish.entrySet()) {
            Long dishId = entry.getKey();
            int requested = entry.getValue();
            if (!menuRepo.deductStock(resolved.date(), dishId, requested)) {
                DailyMenuRowDO row = lockedByDish.get(dishId);
                int remaining = row == null || row.getRemainingStock() == null ? 0 : row.getRemainingStock();
                throw new InsufficientStockException(List.of(
                        new StockShortageDTO(dishId, dishNames.get(dishId), requested, remaining)));
            }
        }

        OrderDO order = new OrderDO();
        order.setOrderNo(generateOrderNo(now));
        order.setUserId(userId);
        order.setDeliveryDate(resolved.date());
        order.setMealPeriod(resolved.mealPeriod());
        order.setAddress(request.address().trim());
        order.setStatus(OrderStatus.PENDING.getValue());
        order.setTotalAmount(MoneyUtils.scale(orderTotal));
        order.setIdempotencyKey(idempotencyKey);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        try {
            orderRepo.insertOrder(order);
        } catch (DuplicateKeyException e) {
            OrderDO concurrent = orderRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
            if (concurrent != null) {
                return toBO(concurrent, orderRepo.listItemsByOrderId(concurrent.getId()));
            }
            throw e;
        }
        for (OrderItemDO itemDO : itemDOs) {
            itemDO.setOrderId(order.getId());
            orderRepo.insertItem(itemDO);
        }
        orderRepo.saveAddressIfAbsent(userId, order.getAddress(), now);
        LocalDate deliveryDate = resolved.date();
        runAfterCommit(() -> {
            menuCache.evictAll();
            stockEventPublisher.publishSnapshot(deliveryDate);
        });
        return toBO(order, itemDOs);
    }

    public List<OrderBO> listOrders(Long userId) {
        List<OrderDO> orders = orderRepo.listByUserId(userId);
        List<OrderBO> result = new ArrayList<>();
        for (OrderDO order : orders) {
            result.add(toBO(order, orderRepo.listItemsByOrderId(order.getId())));
        }
        return result;
    }

    public OrderBO getOrder(Long userId, Long orderId) {
        OrderDO order = orderRepo.findById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Order not found");
        }
        return toBO(order, orderRepo.listItemsByOrderId(order.getId()));
    }

    @Transactional
    public OrderBO cancelOrder(Long userId, Long orderId) {
        OrderDO order = orderRepo.findById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "Order not found");
        }
        if (!OrderStatus.PENDING.getValue().equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS,
                    "Only Pending orders can be cancelled");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!orderRepo.cancelIfPending(order.getId(), userId, now)) {
            throw new BusinessException(ErrorCode.INVALID_ORDER_STATUS,
                    "Only Pending orders can be cancelled");
        }
        order.setStatus(OrderStatus.CANCELLED.getValue());
        order.setUpdatedAt(now);
        List<OrderItemDO> items = orderRepo.listItemsByOrderId(order.getId());
        for (OrderItemDO item : items) {
            menuRepo.restoreStock(order.getDeliveryDate(), item.getDishId(), item.getQuantity());
        }
        LocalDate deliveryDate = order.getDeliveryDate();
        runAfterCommit(() -> {
            menuCache.evictAll();
            stockEventPublisher.publishSnapshot(deliveryDate);
        });
        return toBO(order, items);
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

    private void validateRequest(CreateOrderRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Order request is required");
        }
        if (request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                || request.idempotencyKey().length() > 64) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Valid idempotencyKey is required");
        }
        if (request.address() == null || request.address().isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Delivery address is required");
        }
        if (request.address().length() > 200) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Delivery address must be at most 200 characters");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Order must contain at least one item");
        }
        for (OrderItemRequest item : request.items()) {
            if (item.dishId() == null) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Dish is required");
            }
        }
        String meal = request.mealPeriod() == null ? "Lunch" : request.mealPeriod();
        if (!"Lunch".equalsIgnoreCase(meal) && !"Dinner".equalsIgnoreCase(meal)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid meal period");
        }
    }

    private String normalizeMeal(String meal) {
        return "Dinner".equalsIgnoreCase(meal) ? "Dinner" : "Lunch";
    }

    private String generateOrderNo(LocalDateTime now) {
        String timestamp = now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "WB" + timestamp + suffix;
    }

    private String writeOptions(List<SelectedOptionDTO> options) {
        try {
            return objectMapper.writeValueAsString(options);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Failed to serialize order options");
        }
    }

    private List<SelectedOptionDTO> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<SelectedOptionDTO>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    public OrderBO toBO(OrderDO order, List<OrderItemDO> items) {
        List<OrderItemBO> itemBOs = items.stream()
                .map(i -> new OrderItemBO(
                        i.getId(), i.getDishId(), i.getDishName(), i.getImageUrl(),
                        MoneyUtils.format(i.getUnitPrice()), MoneyUtils.format(i.getOptionsPrice()),
                        i.getQuantity(), MoneyUtils.format(i.getSubtotal()), readOptions(i.getOptionsJson())))
                .toList();
        return new OrderBO(order.getId(), order.getOrderNo(), order.getDeliveryDate(), order.getMealPeriod(),
                order.getAddress(), order.getStatus(), MoneyUtils.format(order.getTotalAmount()),
                order.getCreatedAt() == null ? null : order.getCreatedAt().toString(), itemBOs);
    }
}
