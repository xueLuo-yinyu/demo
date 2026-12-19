package com.webox.auth.service;

import com.webox.auth.model.AuthUser;
import com.webox.auth.model.LoginRequest;
import com.webox.auth.model.LoginResponse;
import com.webox.auth.model.RegisterRequest;
import com.webox.auth.model.UserDO;
import com.webox.auth.model.UserDTO;
import com.webox.auth.model.UserSessionDO;
import com.webox.auth.repo.AuthRepo;
import com.webox.common.enums.Role;
import com.webox.common.exception.BusinessException;
import com.webox.common.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final AuthRepo authRepo;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final int sessionDays;

    public AuthService(AuthRepo authRepo, PasswordEncoder passwordEncoder, Clock clock,
                       @Value("${webox.session-days:7}") int sessionDays) {
        this.authRepo = authRepo;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.sessionDays = sessionDays;
    }

    public UserDTO register(RegisterRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Email and password are required");
        }
        String email = normalizeEmail(request.email());
        validateEmail(email);
        validatePassword(request.password());
        if (authRepo.findUserByEmail(email) != null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "This email is already registered");
        }
        UserDO user = new UserDO();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.EMPLOYEE.name());
        user.setCreatedAt(LocalDateTime.now(clock));
        authRepo.insertUser(user);
        return toDTO(user);
    }

    public LoginResponse login(LoginRequest request) {
        if (request == null || request.email() == null || request.password() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Email and password are required");
        }
        UserDO user = authRepo.findUserByEmail(normalizeEmail(request.email()));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Invalid email or password");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        UserSessionDO session = new UserSessionDO();
        session.setToken(UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", ""));
        session.setUserId(user.getId());
        session.setCreatedAt(now);
        session.setExpiresAt(now.plusDays(sessionDays));
        authRepo.insertSession(session);
        return new LoginResponse(session.getToken(), toDTO(user));
    }

    public AuthUser authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Please log in to continue");
        }
        UserSessionDO session = authRepo.findSession(token);
        LocalDateTime now = LocalDateTime.now(clock);
        if (session == null || session.getExpiresAt() == null || session.getExpiresAt().isBefore(now)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Session expired, please log in again");
        }
        UserDO user = authRepo.findUserById(session.getUserId());
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Please log in to continue");
        }
        return new AuthUser(user.getId(), user.getRole());
    }

    public UserDTO me(String token) {
        AuthUser authUser = authenticate(token);
        UserDO user = authRepo.findUserById(authUser.userId());
        return toDTO(user);
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            authRepo.deleteSession(token);
        }
    }

    public static String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader == null) {
            return null;
        }
        String prefix = "Bearer ";
        if (authorizationHeader.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return authorizationHeader.substring(prefix.length()).trim();
        }
        return null;
    }

    private void validateEmail(String email) {
        if (email == null || email.isEmpty()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Email is required");
        }
        if (email.length() > 200) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Email must be at most 200 characters");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Please enter a valid email address");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Password must be at least 8 characters");
        }
        if (password.length() > 128) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Password must be at most 128 characters");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Password must contain both letters and digits");
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private UserDTO toDTO(UserDO user) {
        return new UserDTO(user.getId(), user.getEmail(), user.getRole());
    }
}
