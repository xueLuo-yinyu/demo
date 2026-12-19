package com.webox.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtils {
    private MoneyUtils() {
    }

    public static BigDecimal scale(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static String format(BigDecimal value) {
        return scale(value).toPlainString();
    }

    public static BigDecimal multiply(BigDecimal unitPrice, int quantity) {
        return scale(scale(unitPrice).multiply(BigDecimal.valueOf(quantity)));
    }
}
