package com.sharelab.application;

import com.sharelab.config.JwtService;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.UnauthorizedException;
import com.sharelab.domain.model.User;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.response.CurrentUserResponse;
import com.sharelab.presentation.dto.response.LoginResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(String email, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        if (!user.isActive()) {
            throw new ForbiddenOperationException("Your user account is inactive.");
        }

        if (!user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Your organization is inactive.");
        }

        String token = jwtService.generateToken(user);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationSeconds(),
                CurrentUserResponse.from(user)
        );
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(Long userId) {
        User user = userRepository.findByIdWithOrganization(userId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found."));

        if (!user.isActive() || !user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Account or organization is inactive.");
        }

        return CurrentUserResponse.from(user);
    }
}
