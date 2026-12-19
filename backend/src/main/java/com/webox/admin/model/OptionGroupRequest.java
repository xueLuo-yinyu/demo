package com.webox.admin.model;

import java.util.List;

public record OptionGroupRequest(String name, Boolean required, List<OptionRequest> options) {
}
