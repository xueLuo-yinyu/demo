package com.webox.menu.model;

import java.util.List;

public record OptionGroupDTO(Long id, String name, boolean required, List<OptionDTO> options) {
}
