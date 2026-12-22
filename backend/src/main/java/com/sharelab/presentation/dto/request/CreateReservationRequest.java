package com.sharelab.presentation.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request payload for creating a new reservation request.
 * Intentionally excludes requester identity, status, and decision fields so
 * they are always assigned and enforced by the backend.
 */
public record CreateReservationRequest(
        @NotNull(message = "Equipment ID must not be null.")
        Long equipmentId,

        @NotNull(message = "Start date must not be null.")
        LocalDate startDate,

        @NotNull(message = "End date must not be null.")
        LocalDate endDate,

        @Size(max = 2000, message = "Request note must not exceed 2000 characters.")
        String requestNote
) {
}
