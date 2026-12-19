package com.webox.menu.model;

import java.time.LocalDate;

public class DailyMenuRowDO {
    private Long id;
    private LocalDate menuDate;
    private Long dishId;
    private Integer totalStock;
    private Integer remainingStock;
    private String dishName;
    private String dishDescription;
    private java.math.BigDecimal price;
    private String category;
    private String protein;
    private String spiceLevel;
    private String imageUrl;
    private Boolean onShelf;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getMenuDate() { return menuDate; }
    public void setMenuDate(LocalDate menuDate) { this.menuDate = menuDate; }
    public Long getDishId() { return dishId; }
    public void setDishId(Long dishId) { this.dishId = dishId; }
    public Integer getTotalStock() { return totalStock; }
    public void setTotalStock(Integer totalStock) { this.totalStock = totalStock; }
    public Integer getRemainingStock() { return remainingStock; }
    public void setRemainingStock(Integer remainingStock) { this.remainingStock = remainingStock; }
    public String getDishName() { return dishName; }
    public void setDishName(String dishName) { this.dishName = dishName; }
    public String getDishDescription() { return dishDescription; }
    public void setDishDescription(String dishDescription) { this.dishDescription = dishDescription; }
    public java.math.BigDecimal getPrice() { return price; }
    public void setPrice(java.math.BigDecimal price) { this.price = price; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getProtein() { return protein; }
    public void setProtein(String protein) { this.protein = protein; }
    public String getSpiceLevel() { return spiceLevel; }
    public void setSpiceLevel(String spiceLevel) { this.spiceLevel = spiceLevel; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Boolean getOnShelf() { return onShelf; }
    public void setOnShelf(Boolean onShelf) { this.onShelf = onShelf; }
}
