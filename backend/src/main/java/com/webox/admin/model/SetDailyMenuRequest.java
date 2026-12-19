package com.webox.admin.model;

import java.time.LocalDate;
import java.util.List;

public record SetDailyMenuRequest(LocalDate date, List<DailyMenuItemRequest> items) {
}
