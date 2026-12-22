package com.sharelab.presentation.dto.request;

import com.sharelab.domain.model.OrganizationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for an ORG_ADMIN to update their own organization's profile.
 * Intentionally excludes {@code active} so organizations cannot be deactivated via profile edits.
 */
public record UpdateOrganizationRequest(
        @NotBlank(message = "Organization name must not be blank.")
        @Size(max = 150, message = "Organization name must not exceed 150 characters.")
        String name,

        @NotNull(message = "Organization type must not be null.")
        OrganizationType type,

        @NotBlank(message = "Organization address must not be blank.")
        @Size(max = 255, message = "Organization address must not exceed 255 characters.")
        String address,

        @NotBlank(message = "Contact email must not be blank.")
        @Email(message = "Contact email must be a valid email address.")
        @Size(max = 150, message = "Contact email must not exceed 150 characters.")
        String contactEmail,

        @Size(max = 30, message = "Phone number must not exceed 30 characters.")
        String phone
) {
}
