package com.sharelab.presentation.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for an ORG_ADMIN to create a new MEMBER account in their own organization.
 * Intentionally excludes {@code role} and {@code organizationId} so callers cannot escalate
 * privileges or provision users in another organization.
 */
public record CreateMemberRequest(
        @NotBlank(message = "Full name must not be blank.")
        @Size(max = 150, message = "Full name must not exceed 150 characters.")
        String fullName,

        @NotBlank(message = "Email must not be blank.")
        @Email(message = "Email must be a valid email address.")
        @Size(max = 150, message = "Email must not exceed 150 characters.")
        String email,

        @NotBlank(message = "Password must not be blank.")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
        String password
) {
}
