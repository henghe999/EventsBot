package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.dto.AuthDto;
import com.example.linear.security.AuthUser;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SecuritySupport securitySupport;

    @PostMapping("/register")
    public ApiResponse<?> register(@Valid @RequestBody AuthDto.RegisterRequest request) {
        return ApiResponse.success(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<?> login(@Valid @RequestBody AuthDto.LoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @PostMapping("/logout")
    public ApiResponse<?> logout() {
        AuthUser authUser = securitySupport.requireLogin();
        authService.logout(authUser);
        return ApiResponse.success();
    }

    @GetMapping("/profile")
    public ApiResponse<?> profile() {
        AuthUser authUser = securitySupport.requireLogin();
        return ApiResponse.success(authService.getProfile(authUser));
    }

    @PutMapping("/password")
    public ApiResponse<?> changePassword(@Valid @RequestBody AuthDto.ChangePasswordRequest request) {
        AuthUser authUser = securitySupport.requireLogin();
        authService.changePassword(authUser, request);
        return ApiResponse.success();
    }
}
