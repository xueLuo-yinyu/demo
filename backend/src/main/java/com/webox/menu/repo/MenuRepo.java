package com.webox.menu.repo;

import com.webox.menu.dao.DailyMenuMapper;
import com.webox.menu.dao.DishMapper;
import com.webox.menu.model.DailyMenuRowDO;
import com.webox.menu.model.DishAllergenDO;
import com.webox.menu.model.DishDO;
import com.webox.menu.model.DishOptionDO;
import com.webox.menu.model.DishOptionGroupDO;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class MenuRepo {
    private final DishMapper dishMapper;
    private final DailyMenuMapper dailyMenuMapper;

    public MenuRepo(DishMapper dishMapper, DailyMenuMapper dailyMenuMapper) {
        this.dishMapper = dishMapper;
        this.dailyMenuMapper = dailyMenuMapper;
    }

    public List<DailyMenuRowDO> listDailyMenuRows(LocalDate date) {
        return dishMapper.listDailyMenuRows(date);
    }

    public DishDO findDishById(Long id) {
        return dishMapper.findById(id);
    }

    public List<DishAllergenDO> listAllAllergens() {
        return dishMapper.listAllAllergens();
    }

    public List<DishOptionGroupDO> listAllOptionGroups() {
        return dishMapper.listAllOptionGroups();
    }

    public List<DishOptionDO> listAllOptions() {
        return dishMapper.listAllOptions();
    }

    public List<String> listAllergensByDishId(Long dishId) {
        return dishMapper.listAllergensByDishId(dishId).stream().map(DishAllergenDO::getAllergen).toList();
    }

    public List<DishOptionGroupDO> listGroupsByDishId(Long dishId) {
        return dishMapper.listGroupsByDishId(dishId);
    }

    public List<DishOptionDO> listOptionsByDishId(Long dishId) {
        return dishMapper.listOptionsByDishId(dishId);
    }

    public List<DishDO> listAllAdmin(String keyword, String category) {
        return dishMapper.listAllAdmin(keyword, category);
    }

    public void insertDish(DishDO dish) {
        dishMapper.insert(dish);
    }

    public void updateDish(DishDO dish) {
        dishMapper.update(dish);
    }

    public void updateOnShelf(Long id, boolean onShelf) {
        dishMapper.updateOnShelf(id, onShelf);
    }

    public void replaceAllergens(Long dishId, List<String> allergens) {
        dishMapper.deleteAllergens(dishId);
        for (String allergen : allergens) {
            dishMapper.insertAllergen(dishId, allergen);
        }
    }

    public void replaceOptionGroups(Long dishId, List<DishOptionGroupDO> groups,
                                    java.util.Map<DishOptionGroupDO, List<DishOptionDO>> optionsByGroup) {
        dishMapper.deleteOptionsByDish(dishId);
        dishMapper.deleteGroupsByDish(dishId);
        for (DishOptionGroupDO group : groups) {
            group.setDishId(dishId);
            dishMapper.insertGroup(group);
            for (DishOptionDO option : optionsByGroup.getOrDefault(group, List.of())) {
                option.setGroupId(group.getId());
                dishMapper.insertOption(option);
            }
        }
    }

    public DailyMenuRowDO findDailyMenuRow(LocalDate date, Long dishId) {
        return dailyMenuMapper.findByDateAndDishId(date, dishId);
    }

    public DailyMenuRowDO findDailyMenuRowById(Long id) {
        return dailyMenuMapper.findById(id);
    }

    public List<DailyMenuRowDO> lockDailyMenuRows(LocalDate date, List<Long> dishIds) {
        if (dishIds == null || dishIds.isEmpty()) {
            return List.of();
        }
        return dailyMenuMapper.selectForUpdate(date, dishIds);
    }

    public List<DailyMenuRowDO> listLowStockRows(LocalDate date, int threshold) {
        return dailyMenuMapper.listLowStockRows(date, threshold);
    }

    public boolean deductStock(LocalDate date, Long dishId, int qty) {
        return dailyMenuMapper.deductStock(date, dishId, qty) > 0;
    }

    public void restoreStock(LocalDate date, Long dishId, int qty) {
        dailyMenuMapper.restoreStock(date, dishId, qty);
    }

    public int countDailyMenuByDate(LocalDate date) {
        return dailyMenuMapper.countByDate(date);
    }

    public List<DailyMenuRowDO> listDailyMenuRowsByDate(LocalDate date) {
        return dailyMenuMapper.listRowsByDate(date);
    }

    public void upsertDailyMenu(LocalDate date, Long dishId, int stock) {
        dailyMenuMapper.upsert(date, dishId, stock);
    }

    public void deleteDailyMenuById(Long id) {
        dailyMenuMapper.deleteById(id);
    }
}
