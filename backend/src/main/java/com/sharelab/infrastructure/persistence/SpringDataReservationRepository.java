package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

interface SpringDataReservationRepository extends JpaRepository<Reservation, Long> {

    @EntityGraph(attributePaths = {"equipment", "equipment.organization", "requestedBy", "requestedBy.organization", "decidedBy"})
    List<Reservation> findByRequestedByIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"equipment", "equipment.organization", "requestedBy", "requestedBy.organization", "decidedBy"})
    List<Reservation> findByEquipmentOrganizationIdOrderByCreatedAtDesc(Long organizationId);

    List<Reservation> findByEquipmentIdAndStatus(Long equipmentId, ReservationStatus status);

    @Query("""
            SELECT COUNT(r) > 0
            FROM Reservation r
            WHERE r.equipment.id = :equipmentId
              AND r.requestedBy.id = :requestedByUserId
              AND r.status = :status
              AND r.startDate <= :endDate
              AND r.endDate >= :startDate
            """)
    boolean existsOverlappingForUser(
            @Param("equipmentId") Long equipmentId,
            @Param("requestedByUserId") Long requestedByUserId,
            @Param("status") ReservationStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT COUNT(r) > 0
            FROM Reservation r
            WHERE r.equipment.id = :equipmentId
              AND r.status = :status
              AND r.startDate <= :endDate
              AND r.endDate >= :startDate
            """)
    boolean existsOverlappingForEquipment(
            @Param("equipmentId") Long equipmentId,
            @Param("status") ReservationStatus status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
