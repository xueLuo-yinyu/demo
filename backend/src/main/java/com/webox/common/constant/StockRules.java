package com.webox.common.constant;

public final class StockRules {
    public static final int LOW_STOCK_THRESHOLD = 3;

    private StockRules() {
    }

    public static boolean isLowStock(Integer remaining) {
        return remaining != null && remaining > 0 && remaining <= LOW_STOCK_THRESHOLD;
    }

    public static boolean isSoldOut(Integer remaining) {
        return remaining == null || remaining <= 0;
    }
}
