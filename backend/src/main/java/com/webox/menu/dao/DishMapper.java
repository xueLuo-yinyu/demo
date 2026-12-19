package com.webox.menu.dao;

import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishAllergenDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.util.List;

public interface DishMapper {

    @Select("SELECT m.id, m.menu_date, m.dish_id, m.total_stock, m.remaining_stock, " +
            "d.name AS dish_name, d.description AS dish_description, d.price, d.category, d.protein, d.spice_level, d.image_url, d.on_shelf " +
            "FROM dishes d JOIN dish_daily_menu m ON m.dish_id = d.id " +
            "WHERE m.menu_date = #{date} AND d.on_shelf = 1 ORDER BY d.id")
    List<DailyMenuRowDO> listDailyMenuRows(LocalDate date);

    @Select("SELECT id, name, description, price, category, protein, spice_level, image_url, on_shelf, created_at, updated_at FROM dishes WHERE id = #{id}")
    DishDO findById(Long id);

    @Select("SELECT dish_id, allergen FROM dish_allergens")
    List<DishAllergenDO> listAllAllergens();

    @Select("SELECT id, dish_id, name, required, sort_order FROM dish_option_groups ORDER BY dish_id, sort_order, id")
    List<DishOptionGroupDO> listAllOptionGroups();

    @Select("SELECT id, group_id, name, price_delta, sort_order FROM dish_options ORDER BY group_id, sort_order, id")
    List<DishOptionDO> listAllOptions();

    @Select("SELECT dish_id, allergen FROM dish_allergens WHERE dish_id = #{dishId}")
    List<DishAllergenDO> listAllergensByDishId(Long dishId);

    @Select("SELECT id, dish_id, name, required, sort_order FROM dish_option_groups WHERE dish_id = #{dishId} ORDER BY sort_order, id")
    List<DishOptionGroupDO> listGroupsByDishId(Long dishId);

    @Select("SELECT o.id, o.group_id, o.name, o.price_delta, o.sort_order FROM dish_options o " +
            "JOIN dish_option_groups g ON g.id = o.group_id WHERE g.dish_id = #{dishId} ORDER BY o.group_id, o.sort_order, o.id")
    List<DishOptionDO> listOptionsByDishId(Long dishId);

    @Select("<script>SELECT id, name, description, price, category, protein, spice_level, image_url, on_shelf, created_at, updated_at " +
            "FROM dishes WHERE 1 = 1 " +
            "<if test='keyword != null and keyword != \"\"'>AND (LOWER(name) LIKE CONCAT('%', LOWER(#{keyword}), '%') OR LOWER(description) LIKE CONCAT('%', LOWER(#{keyword}), '%'))</if> " +
            "<if test='category != null and category != \"\"'>AND category = #{category}</if> " +
            "ORDER BY id</script>")
    List<DishDO> listAllAdmin(@Param("keyword") String keyword, @Param("category") String category);

    @Insert("INSERT INTO dishes (name, description, price, category, protein, spice_level, image_url, on_shelf, created_at, updated_at) " +
            "VALUES (#{name}, #{description}, #{price}, #{category}, #{protein}, #{spiceLevel}, #{imageUrl}, #{onShelf}, #{createdAt}, #{updatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DishDO dish);

    @Update("UPDATE dishes SET name = #{name}, description = #{description}, price = #{price}, category = #{category}, " +
            "protein = #{protein}, spice_level = #{spiceLevel}, image_url = #{imageUrl}, on_shelf = #{onShelf}, updated_at = #{updatedAt} WHERE id = #{id}")
    int update(DishDO dish);

    @Update("UPDATE dishes SET on_shelf = #{onShelf}, updated_at = NOW() WHERE id = #{id}")
    int updateOnShelf(@Param("id") Long id, @Param("onShelf") boolean onShelf);

    @Delete("DELETE FROM dish_allergens WHERE dish_id = #{dishId}")
    int deleteAllergens(Long dishId);

    @Insert("INSERT INTO dish_allergens (dish_id, allergen) VALUES (#{dishId}, #{allergen})")
    int insertAllergen(@Param("dishId") Long dishId, @Param("allergen") String allergen);

    @Delete("DELETE FROM dish_options WHERE group_id IN (SELECT id FROM dish_option_groups WHERE dish_id = #{dishId})")
    int deleteOptionsByDish(Long dishId);

    @Delete("DELETE FROM dish_option_groups WHERE dish_id = #{dishId}")
    int deleteGroupsByDish(Long dishId);

    @Insert("INSERT INTO dish_option_groups (dish_id, name, required, sort_order) VALUES (#{dishId}, #{name}, #{required}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertGroup(DishOptionGroupDO group);

    @Insert("INSERT INTO dish_options (group_id, name, price_delta, sort_order) VALUES (#{groupId}, #{name}, #{priceDelta}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOption(DishOptionDO option);
}
