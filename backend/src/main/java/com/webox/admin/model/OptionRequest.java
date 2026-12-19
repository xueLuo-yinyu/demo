package com.webox.admin.model;

import java.math.BigDecimal;
import java.util.List;

public record OptionRequest(String name, BigDecimal priceDelta) {
}
