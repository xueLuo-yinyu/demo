package com.webox.auth.controller;

import com.webox.auth.model.LoginRequest;
import com.webox.auth.model.LoginResponse;
import com.webox.auth.model.RegisterRequest;
import com.webox.auth.model.UserDTO;
import com.webox.auth.service.AuthService;
import com.webox.common.api.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<UserDTO> register(@RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @GetMapping("/me")
    public Result<UserDTO> me(HttpServletRequest request) {
        String token = AuthService.extractBearerToken(request.getHeader("Authorization"));
        return Result.success(authService.me(token));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String token = AuthService.extractBearerToken(request.getHeader("Authorization"));
        authService.logout(token);
        return Result.success();
    }
}
