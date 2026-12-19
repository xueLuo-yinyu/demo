package com.webox.menu.dao;

import com.webox.menu.model.DailyMenuRowDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;

public interface DailyMenuMapper {

    @Select("SELECT m.id, m.menu_date, m.dish_id, m.total_stock, m.remaining_stock, " +
            "d.name AS dish_name, d.description AS dish_description, d.price, d.category, d.protein, d.spice_level, d.image_url, d.on_shelf " +
            "FROM dish_daily_menu m JOIN dishes d ON d.id = m.dish_id " +
            "WHERE m.menu_date = #{date} AND m.dish_id = #{dishId}")
    DailyMenuRowDO findByDateAndDishId(@Param("date") LocalDate date, @Param("dishId") Long dishId);

    @Select("SELECT id, menu_date, dish_id, total_stock, remaining_stock FROM dish_daily_menu WHERE id = #{id}")
    DailyMenuRowDO findById(Long id);

    @Select("<script>SELECT id, menu_date, dish_id, total_stock, remaining_stock FROM dish_daily_menu " +
            "WHERE menu_date = #{date} AND dish_id IN " +
            "<foreach item='id' collection='dishIds' open='(' separator=',' close=')'>#{id}</foreach> " +
            "ORDER BY dish_id FOR UPDATE</script>")
    List<DailyMenuRowDO> selectForUpdate(@Param("date") LocalDate date, @Param("dishIds") List<Long> dishIds);

    @Select("SELECT m.id, m.menu_date, m.dish_id, m.total_stock, m.remaining_stock, " +
            "d.name AS dish_name, d.description AS dish_description, d.price, d.category, d.protein, d.spice_level, d.image_url, d.on_shelf " +
            "FROM dish_daily_menu m JOIN dishes d ON d.id = m.dish_id " +
            "WHERE m.menu_date = #{date} AND m.remaining_stock <= #{threshold} " +
            "ORDER BY m.remaining_stock ASC, d.name ASC")
    List<DailyMenuRowDO> listLowStockRows(@Param("date") LocalDate date, @Param("threshold") int threshold);

    @Update("UPDATE dish_daily_menu SET remaining_stock = remaining_stock - #{qty} WHERE menu_date = #{date} AND dish_id = #{dishId} AND remaining_stock >= #{qty}")
    int deductStock(@Param("date") LocalDate date, @Param("dishId") Long dishId, @Param("qty") int qty);

    @Update("UPDATE dish_daily_menu SET remaining_stock = remaining_stock + #{qty} WHERE menu_date = #{date} AND dish_id = #{dishId}")
    int restoreStock(@Param("date") LocalDate date, @Param("dishId") Long dishId, @Param("qty") int qty);

    @Select("SELECT COUNT(id) FROM dish_daily_menu WHERE menu_date = #{date}")
    int countByDate(LocalDate date);

    @Select("SELECT m.id, m.menu_date, m.dish_id, m.total_stock, m.remaining_stock, " +
            "d.name AS dish_name, d.description AS dish_description, d.price, d.category, d.protein, d.spice_level, d.image_url, d.on_shelf " +
            "FROM dish_daily_menu m JOIN dishes d ON d.id = m.dish_id WHERE m.menu_date = #{date} ORDER BY m.dish_id")
    List<DailyMenuRowDO> listRowsByDate(LocalDate date);

    @Insert("INSERT INTO dish_daily_menu (menu_date, dish_id, total_stock, remaining_stock) VALUES (#{date}, #{dishId}, #{stock}, #{stock}) " +
            "ON DUPLICATE KEY UPDATE total_stock = VALUES(total_stock), remaining_stock = VALUES(remaining_stock)")
    int upsert(@Param("date") LocalDate date, @Param("dishId") Long dishId, @Param("stock") int stock);

    @Delete("DELETE FROM dish_daily_menu WHERE id = #{id}")
    int deleteById(Long id);
}
