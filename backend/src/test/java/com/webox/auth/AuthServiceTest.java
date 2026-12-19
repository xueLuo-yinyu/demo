package com.webox.auth;

import com.webox.auth.model.AuthUser;
import com.webox.auth.model.LoginRequest;
import com.webox.auth.model.LoginResponse;
import com.webox.auth.model.RegisterRequest;
import com.webox.auth.model.UserDO;
import com.webox.auth.model.UserSessionDO;
import com.webox.auth.repo.AuthRepo;
import com.webox.auth.service.AuthService;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private AuthRepo authRepo;
    private AuthService authService;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-19T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        authRepo = mock(AuthRepo.class);
        authService = new AuthService(authRepo, encoder, clock, 7);
    }

    @Test
    void registerRejectsInvalidEmail() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> authService.register(new RegisterRequest("not-an-email", "Password1")));
        assertEquals(ErrorCode.VALIDATION_ERROR, e.getErrorCode());
    }

    @Test
    void registerRejectsWeakPassword() {
        assertThrows(BusinessException.class,
                () -> authService.register(new RegisterRequest("a@b.com", "short1")));
        assertThrows(BusinessException.class,
                () -> authService.register(new RegisterRequest("a@b.com", "onlyletters")));
        assertThrows(BusinessException.class,
                () -> authService.register(new RegisterRequest("a@b.com", "12345678")));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        UserDO existing = new UserDO();
        existing.setEmail("a@b.com");
        when(authRepo.findUserByEmail("a@b.com")).thenReturn(existing);
        BusinessException e = assertThrows(BusinessException.class,
                () -> authService.register(new RegisterRequest("A@B.com", "Password1")));
        assertEquals(ErrorCode.VALIDATION_ERROR, e.getErrorCode());
        verify(authRepo, never()).insertUser(any());
    }

    @Test
    void registerHashesPasswordAndAssignsEmployeeRole() {
        authService.register(new RegisterRequest(" New.User@Example.com ", "Password1"));
        ArgumentCaptor<UserDO> captor = ArgumentCaptor.forClass(UserDO.class);
        verify(authRepo).insertUser(captor.capture());
        UserDO saved = captor.getValue();
        assertEquals("new.user@example.com", saved.getEmail());
        assertEquals("EMPLOYEE", saved.getRole());
        assertNotEquals("Password1", saved.getPasswordHash());
        assertTrue(encoder.matches("Password1", saved.getPasswordHash()));
    }

    @Test
    void loginRejectsWrongPassword() {
        UserDO user = new UserDO();
        user.setId(1L);
        user.setEmail("a@b.com");
        user.setPasswordHash(encoder.encode("Password1"));
        user.setRole("EMPLOYEE");
        when(authRepo.findUserByEmail("a@b.com")).thenReturn(user);
        BusinessException e = assertThrows(BusinessException.class,
                () -> authService.login(new LoginRequest("a@b.com", "Wrong1234")));
        assertEquals(ErrorCode.VALIDATION_ERROR, e.getErrorCode());
        verify(authRepo, never()).insertSession(any());
    }

    @Test
    void loginCreatesSessionToken() {
        UserDO user = new UserDO();
        user.setId(1L);
        user.setEmail("a@b.com");
        user.setPasswordHash(encoder.encode("Password1"));
        user.setRole("EMPLOYEE");
        when(authRepo.findUserByEmail("a@b.com")).thenReturn(user);
        LoginResponse response = authService.login(new LoginRequest("a@b.com", "Password1"));
        assertNotNull(response.token());
        assertEquals(64, response.token().length());
        assertEquals("EMPLOYEE", response.user().role());
        ArgumentCaptor<UserSessionDO> captor = ArgumentCaptor.forClass(UserSessionDO.class);
        verify(authRepo).insertSession(captor.capture());
        assertTrue(captor.getValue().getExpiresAt().isAfter(LocalDateTime.now(clock)));
    }

    @Test
    void authenticateRejectsExpiredSession() {
        UserSessionDO session = new UserSessionDO();
        session.setToken("t");
        session.setUserId(1L);
        session.setExpiresAt(LocalDateTime.now(clock).minusMinutes(1));
        when(authRepo.findSession("t")).thenReturn(session);
        BusinessException e = assertThrows(BusinessException.class, () -> authService.authenticate("t"));
        assertEquals(ErrorCode.UNAUTHORIZED, e.getErrorCode());
    }

    @Test
    void authenticateReturnsUserForValidSession() {
        UserSessionDO session = new UserSessionDO();
        session.setToken("t");
        session.setUserId(5L);
        session.setExpiresAt(LocalDateTime.now(clock).plusDays(1));
        UserDO user = new UserDO();
        user.setId(5L);
        user.setRole("ADMIN");
        when(authRepo.findSession("t")).thenReturn(session);
        when(authRepo.findUserById(5L)).thenReturn(user);
        AuthUser authUser = authService.authenticate("t");
        assertEquals(5L, authUser.userId());
        assertEquals("ADMIN", authUser.role());
    }
}
