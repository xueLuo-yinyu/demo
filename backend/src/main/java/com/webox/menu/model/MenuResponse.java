package com.webox.menu.model;

import java.time.LocalDate;
import java.util.List;

public record MenuResponse(LocalDate date, List<MenuItemDTO> items) {
}
