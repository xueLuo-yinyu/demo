package com.webox.menu.model;

import java.time.LocalDate;
import java.util.List;

public record StockSnapshotDTO(
        LocalDate date,
        List<StockSnapshotItemDTO> items
) {
}
