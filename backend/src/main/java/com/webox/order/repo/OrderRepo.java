package com.webox.order.repo;

import com.webox.auth.dao.UserMapper;
import com.webox.order.dao.AddressMapper;
import com.webox.order.dao.OrderMapper;
import com.webox.order.model.DailyStatDO;
import com.webox.order.model.MealPeriodCountDO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.StatusCountDO;
import com.webox.order.model.TopDishDO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class OrderRepo {
    private final OrderMapper orderMapper;
    private final AddressMapper addressMapper;
    private final UserMapper userMapper;

    public OrderRepo(OrderMapper orderMapper, AddressMapper addressMapper, UserMapper userMapper) {
        this.orderMapper = orderMapper;
        this.addressMapper = addressMapper;
        this.userMapper = userMapper;
    }

    public void lockUser(Long userId) {
        userMapper.lockById(userId);
    }

    public OrderDO insertOrder(OrderDO order) {
        orderMapper.insert(order);
        return order;
    }

    public void insertItem(OrderItemDO item) {
        orderMapper.insertItem(item);
    }

    public OrderDO findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey) {
        return orderMapper.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
    }

    public OrderDO findActiveOrder(Long userId, LocalDate date, String mealPeriod) {
        return orderMapper.findActiveOrder(userId, date, mealPeriod);
    }

    public OrderDO findById(Long id) {
        return orderMapper.findById(id);
    }

    public List<OrderDO> listByUserId(Long userId) {
        return orderMapper.listByUserId(userId);
    }

    public List<OrderItemDO> listItemsByOrderId(Long orderId) {
        return orderMapper.listItemsByOrderId(orderId);
    }

    public void updateStatus(Long id, String status, LocalDateTime updatedAt) {
        orderMapper.updateStatus(id, status, updatedAt);
    }

    public boolean cancelIfPending(Long id, Long userId, LocalDateTime updatedAt) {
        return orderMapper.cancelIfPending(id, userId, updatedAt) > 0;
    }

    public boolean updateStatusIfCurrent(Long id, String currentStatus, String nextStatus, LocalDateTime updatedAt) {
        return orderMapper.updateStatusIfCurrent(id, currentStatus, nextStatus, updatedAt) > 0;
    }

    public List<OrderDO> listAdmin(String status, LocalDate date) {
        return orderMapper.listAdmin(status, date);
    }

    public long countAllOrders() {
        return orderMapper.countAll();
    }

    public BigDecimal sumRevenue() {
        return orderMapper.sumRevenue();
    }

    public List<StatusCountDO> countByStatus() {
        return orderMapper.countByStatus();
    }

    public List<TopDishDO> topDishes() {
        return orderMapper.topDishes();
    }

    public long countOrdersBetween(LocalDateTime start, LocalDateTime end) {
        return orderMapper.countOrdersBetween(start, end);
    }

    public BigDecimal sumRevenueBetween(LocalDateTime start, LocalDateTime end) {
        return orderMapper.sumRevenueBetween(start, end);
    }

    public List<StatusCountDO> countByStatusBetween(LocalDateTime start, LocalDateTime end) {
        return orderMapper.countByStatusBetween(start, end);
    }

    public List<MealPeriodCountDO> countByMealPeriodBetween(LocalDateTime start, LocalDateTime end) {
        return orderMapper.countByMealPeriodBetween(start, end);
    }

    public List<DailyStatDO> dailyStatsBetween(LocalDateTime start, LocalDateTime end) {
        return orderMapper.dailyStatsBetween(start, end);
    }

    public List<Long> listRecentOrderedDishIds(Long userId, LocalDateTime since) {
        return orderMapper.listRecentOrderedDishIds(userId, since);
    }

    public List<String> listAddresses(Long userId) {
        return addressMapper.listByUserId(userId);
    }

    public void saveAddressIfAbsent(Long userId, String address, LocalDateTime now) {
        if (addressMapper.countByUserIdAndAddress(userId, address) == 0) {
            addressMapper.insert(userId, address, now);
        }
    }
}
