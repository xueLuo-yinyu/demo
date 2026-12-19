package com.webox.order.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DailyStatDO {
    private LocalDate statDate;
    private Long orderCount;
    private BigDecimal revenue;

    public LocalDate getStatDate() { return statDate; }
    public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
    public Long getOrderCount() { return orderCount; }
    public void setOrderCount(Long orderCount) { this.orderCount = orderCount; }
    public BigDecimal getRevenue() { return revenue; }
    public void setRevenue(BigDecimal revenue) { this.revenue = revenue; }
}
