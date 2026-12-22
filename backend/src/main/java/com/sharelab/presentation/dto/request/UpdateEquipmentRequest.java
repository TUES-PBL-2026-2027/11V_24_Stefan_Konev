package com.sharelab.presentation.dto.request;

import com.sharelab.domain.model.EquipmentCondition;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for an ORG_ADMIN to update details of their own organization's equipment.
 * Intentionally excludes {@code organizationId} and {@code status}; lifecycle changes go through
 * dedicated deactivate/reactivate endpoints.
 */
public record UpdateEquipmentRequest(
        @NotBlank(message = "Equipment name must not be blank.")
        @Size(max = 150, message = "Equipment name must not exceed 150 characters.")
        String name,

        @NotBlank(message = "Equipment description must not be blank.")
        @Size(max = 5000, message = "Equipment description must not exceed 5000 characters.")
        String description,

        @Size(max = 100, message = "Equipment model must not exceed 100 characters.")
        String model,

        @NotNull(message = "Equipment condition must not be null.")
        EquipmentCondition condition,

        @NotNull(message = "Category ID must not be null.")
        Long categoryId
) {
}
