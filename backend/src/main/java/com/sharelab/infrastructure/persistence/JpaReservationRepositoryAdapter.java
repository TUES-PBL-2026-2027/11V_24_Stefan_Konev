package com.sharelab.infrastructure.persistence;

import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;
import com.sharelab.domain.repository.ReservationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaReservationRepositoryAdapter implements ReservationRepository {

    private final SpringDataReservationRepository springDataRepository;

    public JpaReservationRepositoryAdapter(SpringDataReservationRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return springDataRepository.findById(id);
    }

    @Override
    public List<Reservation> findByRequestedByIdOrderByCreatedAtDesc(Long userId) {
        return springDataRepository.findByRequestedByIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public List<Reservation> findByEquipmentOrganizationIdOrderByCreatedAtDesc(Long organizationId) {
        return springDataRepository.findByEquipmentOrganizationIdOrderByCreatedAtDesc(organizationId);
    }

    @Override
    public List<Reservation> findByEquipmentIdAndStatus(Long equipmentId, ReservationStatus status) {
        return springDataRepository.findByEquipmentIdAndStatus(equipmentId, status);
    }

    @Override
    public boolean existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
            Long equipmentId,
            Long requestedByUserId,
            ReservationStatus status,
            LocalDate startDate,
            LocalDate endDate
    ) {
        return springDataRepository.existsOverlappingForUser(
                equipmentId,
                requestedByUserId,
                status,
                startDate,
                endDate
        );
    }

    @Override
    public boolean existsOverlappingByEquipmentIdAndStatus(
            Long equipmentId,
            ReservationStatus status,
            LocalDate startDate,
            LocalDate endDate
    ) {
        return springDataRepository.existsOverlappingForEquipment(
                equipmentId,
                status,
                startDate,
                endDate
        );
    }

    @Override
    public Reservation save(Reservation reservation) {
        return springDataRepository.save(reservation);
    }
}
