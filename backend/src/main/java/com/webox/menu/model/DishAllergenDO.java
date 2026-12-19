package com.webox.menu.model;

public class DishAllergenDO {
    private Long dishId;
    private String allergen;

    public Long getDishId() { return dishId; }
    public void setDishId(Long dishId) { this.dishId = dishId; }
    public String getAllergen() { return allergen; }
    public void setAllergen(String allergen) { this.allergen = allergen; }
}
