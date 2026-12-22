package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;

import java.time.Instant;

/**
 * Public representation of a user account for organization administration.
 * Never exposes {@code passwordHash}.
 */
public record UserResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean active,
        Long organizationId,
        Instant createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getOrganization().getId(),
                user.getCreatedAt()
        );
    }
}
