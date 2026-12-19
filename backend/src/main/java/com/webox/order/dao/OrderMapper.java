package com.webox.order.dao;

import com.webox.order.model.DailyStatDO;
import com.webox.order.model.MealPeriodCountDO;
import com.webox.order.model.OrderDO;
import com.webox.order.model.OrderItemDO;
import com.webox.order.model.StatusCountDO;
import com.webox.order.model.TopDishDO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface OrderMapper {

    @Insert("INSERT INTO orders (order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at) " +
            "VALUES (#{orderNo}, #{userId}, #{deliveryDate}, #{mealPeriod}, #{address}, #{status}, #{totalAmount}, #{idempotencyKey}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OrderDO order);

    @Insert("INSERT INTO order_items (order_id, dish_id, dish_name, image_url, unit_price, options_json, options_price, quantity, subtotal) " +
            "VALUES (#{orderId}, #{dishId}, #{dishName}, #{imageUrl}, #{unitPrice}, #{optionsJson}, #{optionsPrice}, #{quantity}, #{subtotal})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertItem(OrderItemDO item);

    @Select("SELECT id, order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at " +
            "FROM orders WHERE user_id = #{userId} AND idempotency_key = #{idempotencyKey}")
    OrderDO findByUserIdAndIdempotencyKey(@Param("userId") Long userId, @Param("idempotencyKey") String idempotencyKey);

    @Select("SELECT id, order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at " +
            "FROM orders WHERE user_id = #{userId} AND delivery_date = #{date} AND meal_period = #{mealPeriod} AND status IN ('Pending', 'Confirmed') LIMIT 1")
    OrderDO findActiveOrder(@Param("userId") Long userId, @Param("date") LocalDate date, @Param("mealPeriod") String mealPeriod);

    @Select("SELECT id, order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at FROM orders WHERE id = #{id}")
    OrderDO findById(Long id);

    @Select("SELECT id, order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at " +
            "FROM orders WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC")
    List<OrderDO> listByUserId(Long userId);

    @Select("SELECT id, order_id, dish_id, dish_name, image_url, unit_price, options_json, options_price, quantity, subtotal " +
            "FROM order_items WHERE order_id = #{orderId} ORDER BY id")
    List<OrderItemDO> listItemsByOrderId(Long orderId);

    @Update("UPDATE orders SET status = #{status}, updated_at = #{updatedAt} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE orders SET status = 'Cancelled', updated_at = #{updatedAt} " +
            "WHERE id = #{id} AND user_id = #{userId} AND status = 'Pending'")
    int cancelIfPending(@Param("id") Long id, @Param("userId") Long userId, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE orders SET status = #{nextStatus}, updated_at = #{updatedAt} " +
            "WHERE id = #{id} AND status = #{currentStatus}")
    int updateStatusIfCurrent(@Param("id") Long id, @Param("currentStatus") String currentStatus,
                              @Param("nextStatus") String nextStatus, @Param("updatedAt") LocalDateTime updatedAt);

    @Select("<script>SELECT id, order_no, user_id, delivery_date, meal_period, address, status, total_amount, idempotency_key, created_at, updated_at " +
            "FROM orders WHERE 1 = 1 " +
            "<if test='status != null and status != \"\"'>AND status = #{status}</if> " +
            "<if test='date != null'>AND delivery_date = #{date}</if> " +
            "ORDER BY created_at DESC, id DESC</script>")
    List<OrderDO> listAdmin(@Param("status") String status, @Param("date") LocalDate date);

    @Select("SELECT COUNT(id) FROM orders")
    long countAll();

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM orders WHERE status != 'Cancelled'")
    java.math.BigDecimal sumRevenue();

    @Select("SELECT status, COUNT(id) AS count FROM orders GROUP BY status")
    List<StatusCountDO> countByStatus();

    @Select("SELECT oi.dish_name AS name, SUM(oi.quantity) AS quantity, SUM(oi.subtotal) AS revenue " +
            "FROM order_items oi JOIN orders o ON o.id = oi.order_id " +
            "WHERE o.status != 'Cancelled' GROUP BY oi.dish_name " +
            "ORDER BY quantity DESC, revenue DESC, oi.dish_name ASC LIMIT 10")
    List<TopDishDO> topDishes();

    @Select("SELECT COUNT(id) FROM orders WHERE created_at >= #{start} AND created_at < #{end}")
    long countOrdersBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM orders " +
            "WHERE created_at >= #{start} AND created_at < #{end} AND status != 'Cancelled'")
    java.math.BigDecimal sumRevenueBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT status, COUNT(id) AS count FROM orders " +
            "WHERE created_at >= #{start} AND created_at < #{end} GROUP BY status")
    List<StatusCountDO> countByStatusBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT meal_period, COUNT(id) AS count FROM orders " +
            "WHERE created_at >= #{start} AND created_at < #{end} AND status != 'Cancelled' GROUP BY meal_period")
    List<MealPeriodCountDO> countByMealPeriodBetween(@Param("start") LocalDateTime start,
                                                     @Param("end") LocalDateTime end);

    @Select("SELECT DATE(created_at) AS stat_date, COUNT(id) AS order_count, COALESCE(SUM(total_amount), 0) AS revenue " +
            "FROM orders WHERE created_at >= #{start} AND created_at < #{end} AND status != 'Cancelled' " +
            "GROUP BY DATE(created_at) ORDER BY stat_date")
    List<DailyStatDO> dailyStatsBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT DISTINCT oi.dish_id FROM order_items oi JOIN orders o ON o.id = oi.order_id " +
            "WHERE o.user_id = #{userId} AND o.status != 'Cancelled' AND o.created_at >= #{since}")
    List<Long> listRecentOrderedDishIds(@Param("userId") Long userId, @Param("since") LocalDateTime since);
}
