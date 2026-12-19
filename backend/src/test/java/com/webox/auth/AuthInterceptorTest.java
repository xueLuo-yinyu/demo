package com.webox.auth;

import com.webox.auth.model.AuthUser;
import com.webox.auth.service.AuthService;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import com.webox.config.AuthInterceptor;
import com.webox.config.CurrentUser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthInterceptorTest {

    @Test
    void employeeIsForbiddenFromAdminPath() {
        AuthService authService = mock(AuthService.class);
        when(authService.authenticate("tok")).thenReturn(new AuthUser(2L, "EMPLOYEE"));
        AuthInterceptor interceptor = new AuthInterceptor(authService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/dashboard");
        request.addHeader("Authorization", "Bearer tok");
        BusinessException e = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(ErrorCode.FORBIDDEN, e.getErrorCode());
    }

    @Test
    void adminIsAllowedAndAttributesAreSet() {
        AuthService authService = mock(AuthService.class);
        when(authService.authenticate("tok")).thenReturn(new AuthUser(1L, "ADMIN"));
        AuthInterceptor interceptor = new AuthInterceptor(authService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/admin/dashboard");
        request.addHeader("Authorization", "Bearer tok");
        assertTrue(interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(1L, CurrentUser.userId(request));
        assertEquals("ADMIN", CurrentUser.role(request));
    }

    @Test
    void missingTokenIsRejected() {
        AuthService authService = mock(AuthService.class);
        when(authService.authenticate(null)).thenThrow(new BusinessException(ErrorCode.UNAUTHORIZED, "Please log in"));
        AuthInterceptor interceptor = new AuthInterceptor(authService);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/menu");
        BusinessException e = assertThrows(BusinessException.class,
                () -> interceptor.preHandle(request, new MockHttpServletResponse(), new Object()));
        assertEquals(ErrorCode.UNAUTHORIZED, e.getErrorCode());
    }
}
