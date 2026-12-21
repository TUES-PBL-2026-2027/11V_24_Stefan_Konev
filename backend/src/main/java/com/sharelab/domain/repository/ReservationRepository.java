package com.sharelab.domain.repository;

import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository {

    Optional<Reservation> findById(Long id);

    List<Reservation> findByRequestedByIdOrderByCreatedAtDesc(Long userId);

    List<Reservation> findByEquipmentOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    List<Reservation> findByEquipmentIdAndStatus(Long equipmentId, ReservationStatus status);

    boolean existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
            Long equipmentId,
            Long requestedByUserId,
            ReservationStatus status,
            LocalDate startDate,
            LocalDate endDate
    );

    boolean existsOverlappingByEquipmentIdAndStatus(
            Long equipmentId,
            ReservationStatus status,
            LocalDate startDate,
            LocalDate endDate
    );

    Reservation save(Reservation reservation);
}
