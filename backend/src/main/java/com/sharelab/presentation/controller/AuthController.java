package com.sharelab.presentation.controller;

import com.sharelab.application.AuthService;
import com.sharelab.config.AuthenticatedUser;
import com.sharelab.presentation.dto.request.LoginRequest;
import com.sharelab.presentation.dto.response.CurrentUserResponse;
import com.sharelab.presentation.dto.response.LoginResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request.email(), request.password());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    public ResponseEntity<CurrentUserResponse> me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        CurrentUserResponse response = authService.getCurrentUser(currentUser.getUserId());
        return ResponseEntity.ok(response);
    }
}
