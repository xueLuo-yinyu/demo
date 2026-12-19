package com.webox.config;

import jakarta.servlet.http.HttpServletRequest;

public final class CurrentUser {
    public static final String USER_ID_ATTR = "currentUserId";
    public static final String ROLE_ATTR = "currentUserRole";

    private CurrentUser() {
    }

    public static Long userId(HttpServletRequest request) {
        Object value = request.getAttribute(USER_ID_ATTR);
        return value == null ? null : (Long) value;
    }

    public static String role(HttpServletRequest request) {
        Object value = request.getAttribute(ROLE_ATTR);
        return value == null ? null : (String) value;
    }
}
