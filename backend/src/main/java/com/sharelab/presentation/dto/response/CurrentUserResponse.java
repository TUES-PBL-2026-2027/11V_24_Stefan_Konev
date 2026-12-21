package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;

public record CurrentUserResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean active,
        Long organizationId,
        String organizationName,
        OrganizationType organizationType
) {

    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getOrganization().getId(),
                user.getOrganization().getName(),
                user.getOrganization().getType()
        );
    }
}
