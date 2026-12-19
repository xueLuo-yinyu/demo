package com.webox.order.model;

import java.math.BigDecimal;

public class TopDishDO {
    private String name;
    private Long quantity;
    private BigDecimal revenue;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getQuantity() { return quantity; }
    public void setQuantity(Long quantity) { this.quantity = quantity; }
    public BigDecimal getRevenue() { return revenue; }
    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
}
