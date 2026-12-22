package com.sharelab.application;

import com.sharelab.domain.exception.BusinessRuleException;
import com.sharelab.domain.exception.ConflictException;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;
import com.sharelab.domain.model.User;
import com.sharelab.domain.repository.EquipmentRepository;
import com.sharelab.domain.repository.ReservationRepository;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.CreateReservationRequest;
import com.sharelab.presentation.dto.response.ReservationResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class ReservationService {

    private final ReservationRepository reservationRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;

    public ReservationService(
            ReservationRepository reservationRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository
    ) {
        this.reservationRepository = reservationRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ReservationResponse createReservation(Long actingUserId, CreateReservationRequest request) {
        // Checks 1-3: authenticated active requester belonging to an active organization
        User requester = requireActiveUser(actingUserId);

        // Check 4: target equipment exists
        Equipment equipment = equipmentRepository.findById(request.equipmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found."));

        // Check 5: target equipment's organization is active and equipment is ACTIVE
        if (!equipment.getOrganization().isActive()) {
            throw new ConflictException("Equipment belonging to an inactive organization cannot be reserved.");
        }
        if (!equipment.isActive()) {
            throw new ConflictException("This equipment is currently inactive and cannot be reserved.");
        }

        // Check 6: target equipment does not belong to requester's own organization
        if (equipment.isOwnedBy(requester.getOrganization().getId())) {
            throw new BusinessRuleException("You cannot reserve equipment belonging to your own organization.");
        }

        // Check 7: start_date cannot be in the past
        if (request.startDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Start date cannot be in the past.");
        }

        // Check 8: end_date >= start_date
        if (request.endDate().isBefore(request.startDate())) {
            throw new BusinessRuleException("End date cannot be before start date.");
        }

        // Check 9: same user cannot have an overlapping PENDING request for the same equipment
        boolean hasOverlappingPending = reservationRepository
                .existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                        equipment.getId(),
                        requester.getId(),
                        ReservationStatus.PENDING,
                        request.startDate(),
                        request.endDate()
                );
        if (hasOverlappingPending) {
            throw new ConflictException(
                    "You already have an overlapping pending reservation request for this equipment."
            );
        }

        Reservation reservation = new Reservation(
                equipment,
                requester,
                request.startDate(),
                request.endDate(),
                request.requestNote()
        );
        Reservation saved = reservationRepository.save(reservation);
        return ReservationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listMyReservations(Long actingUserId) {
        User user = requireActiveUser(actingUserId);
        return reservationRepository.findByRequestedByIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listIncomingReservations(Long actingAdminId) {
        User admin = requireActiveOrgAdmin(actingAdminId);
        return reservationRepository.findByEquipmentOrganizationIdOrderByCreatedAtDesc(
                        admin.getOrganization().getId()
                ).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    private User requireActiveUser(Long userId) {
        User user = userRepository.findByIdWithOrganization(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Acting user not found."));

        if (!user.isActive() || !user.getOrganization().isActive()) {
            throw new ForbiddenOperationException("Your account or organization is inactive.");
        }

        return user;
    }

    private User requireActiveOrgAdmin(Long actingAdminId) {
        User user = requireActiveUser(actingAdminId);
        if (!user.isOrgAdmin()) {
            throw new ForbiddenOperationException("Only an organization administrator can perform this action.");
        }
        return user;
    }
}
