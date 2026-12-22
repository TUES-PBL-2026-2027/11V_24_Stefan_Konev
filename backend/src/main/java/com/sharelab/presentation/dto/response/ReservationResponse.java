package com.sharelab.presentation.dto.response;

import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;
import com.sharelab.domain.model.User;

import java.time.Instant;
import java.time.LocalDate;

public record ReservationResponse(
        Long id,
        Long equipmentId,
        String equipmentName,
        String equipmentModel,
        EquipmentStatus equipmentStatus,
        Long equipmentOrganizationId,
        String equipmentOrganizationName,
        Long requestedByUserId,
        String requestedByFullName,
        String requestedByEmail,
        Long requestedByOrganizationId,
        String requestedByOrganizationName,
        LocalDate startDate,
        LocalDate endDate,
        ReservationStatus status,
        String requestNote,
        Instant createdAt,
        Long decidedByUserId,
        String decidedByFullName,
        Instant decidedAt
) {

    public static ReservationResponse from(Reservation reservation) {
        User decidedBy = reservation.getDecidedBy();
        return new ReservationResponse(
                reservation.getId(),
                reservation.getEquipment().getId(),
                reservation.getEquipment().getName(),
                reservation.getEquipment().getModel(),
                reservation.getEquipment().getStatus(),
                reservation.getEquipment().getOrganization().getId(),
                reservation.getEquipment().getOrganization().getName(),
                reservation.getRequestedBy().getId(),
                reservation.getRequestedBy().getFullName(),
                reservation.getRequestedBy().getEmail(),
                reservation.getRequestedBy().getOrganization().getId(),
                reservation.getRequestedBy().getOrganization().getName(),
                reservation.getStartDate(),
                reservation.getEndDate(),
                reservation.getStatus(),
                reservation.getRequestNote(),
                reservation.getCreatedAt(),
                decidedBy != null ? decidedBy.getId() : null,
                decidedBy != null ? decidedBy.getFullName() : null,
                reservation.getDecidedAt()
        );
    }
}
