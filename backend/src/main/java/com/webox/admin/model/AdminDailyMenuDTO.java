package com.webox.admin.model;

import java.time.LocalDate;
import java.util.List;

public record AdminDailyMenuDTO(LocalDate date, List<AdminDailyMenuItemDTO> items) {
}
