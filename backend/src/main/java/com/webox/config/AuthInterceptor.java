package com.webox.config;

import com.webox.auth.model.AuthUser;
import com.webox.auth.service.AuthService;
import com.webox.common.enums.Role;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        if (path.equals("/api/auth/register") || path.equals("/api/auth/login")) {
            return true;
        }
        String token = AuthService.extractBearerToken(request.getHeader("Authorization"));
        AuthUser authUser = authService.authenticate(token);
        request.setAttribute(CurrentUser.USER_ID_ATTR, authUser.userId());
        request.setAttribute(CurrentUser.ROLE_ATTR, authUser.role());
        if (path.startsWith("/api/admin/") && !Role.ADMIN.name().equals(authUser.role())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Admin access required");
        }
        return true;
    }
}
