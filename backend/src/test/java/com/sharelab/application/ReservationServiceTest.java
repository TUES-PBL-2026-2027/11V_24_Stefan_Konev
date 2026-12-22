package com.sharelab.application;

import com.sharelab.TestFixtures;
import com.sharelab.domain.exception.BusinessRuleException;
import com.sharelab.domain.exception.ConflictException;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.ResourceNotFoundException;
import com.sharelab.domain.model.Category;
import com.sharelab.domain.model.Equipment;
import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.Reservation;
import com.sharelab.domain.model.ReservationStatus;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.EquipmentRepository;
import com.sharelab.domain.repository.ReservationRepository;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.CreateReservationRequest;
import com.sharelab.presentation.dto.response.ReservationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReservationService reservationService;

    private Organization ownerOrg;
    private Organization requesterOrg;
    private User ownerAdmin;
    private User requesterMember;
    private User secondRequesterMember;
    private Category laptops;
    private Equipment activeEquipment;

    @BeforeEach
    void setUp() {
        ownerOrg = TestFixtures.organization(1L, "Tech University", OrganizationType.UNIVERSITY, true);
        requesterOrg = TestFixtures.organization(2L, "City High School", OrganizationType.SCHOOL, true);
        ownerAdmin = TestFixtures.user(10L, "Owner Admin", "admin@tech.edu", UserRole.ORG_ADMIN, ownerOrg, true);
        requesterMember = TestFixtures.user(20L, "Requester One", "one@city.edu", UserRole.MEMBER, requesterOrg, true);
        secondRequesterMember = TestFixtures.user(21L, "Requester Two", "two@city.edu", UserRole.MEMBER, requesterOrg, true);
        laptops = TestFixtures.category(1L, "Laptops");
        activeEquipment = TestFixtures.equipment(100L, "ThinkPad X1", laptops, ownerOrg, EquipmentStatus.ACTIVE);
    }

    @Nested
    @DisplayName("createReservation")
    class CreateReservationTests {

        @Test
        @DisplayName("creates PENDING reservation with null decision fields and trimmed note")
        void createsValidReservation() {
            LocalDate start = LocalDate.now().plusDays(2);
            LocalDate end = LocalDate.now().plusDays(5);
            CreateReservationRequest request = new CreateReservationRequest(
                    activeEquipment.getId(), start, end, "  For robotics workshop  "
            );

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId()))
                    .thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), requesterMember.getId(), ReservationStatus.PENDING, start, end))
                    .thenReturn(false);
            when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> {
                Reservation r = inv.getArgument(0);
                org.springframework.test.util.ReflectionTestUtils.setField(r, "id", 500L);
                org.springframework.test.util.ReflectionTestUtils.setField(r, "createdAt", TestFixtures.DEFAULT_TIMESTAMP);
                return r;
            });

            ReservationResponse response = reservationService.createReservation(requesterMember.getId(), request);

            assertThat(response.id()).isEqualTo(500L);
            assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
            assertThat(response.decidedByUserId()).isNull();
            assertThat(response.decidedByFullName()).isNull();
            assertThat(response.decidedAt()).isNull();
            assertThat(response.requestNote()).isEqualTo("For robotics workshop");
            assertThat(response.startDate()).isEqualTo(start);
            assertThat(response.endDate()).isEqualTo(end);
            assertThat(response.equipmentId()).isEqualTo(activeEquipment.getId());
            assertThat(response.requestedByUserId()).isEqualTo(requesterMember.getId());

            ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
            verify(reservationRepository).save(captor.capture());
            assertThat(captor.getValue().getDecidedBy()).isNull();
            assertThat(captor.getValue().getDecidedAt()).isNull();
            assertThat(captor.getValue().isPending()).isTrue();
        }

        @Test
        @DisplayName("accepts one-day reservation starting today")
        void acceptsOneDayReservationToday() {
            LocalDate today = LocalDate.now();
            CreateReservationRequest request = new CreateReservationRequest(
                    activeEquipment.getId(), today, today, null
            );

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId()))
                    .thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), requesterMember.getId(), ReservationStatus.PENDING, today, today))
                    .thenReturn(false);
            when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

            ReservationResponse response = reservationService.createReservation(requesterMember.getId(), request);

            assertThat(response.startDate()).isEqualTo(today);
            assertThat(response.endDate()).isEqualTo(today);
            assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
            assertThat(response.decidedByUserId()).isNull();
            assertThat(response.decidedAt()).isNull();
        }

        @Test
        @DisplayName("rejects start date in the past")
        void rejectsStartDateInPast() {
            LocalDate yesterday = LocalDate.now().minusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(
                    activeEquipment.getId(), yesterday, yesterday.plusDays(2), null
            );

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId()))
                    .thenReturn(Optional.of(activeEquipment));

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("past");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects end date before start date")
        void rejectsEndDateBeforeStartDate() {
            LocalDate start = LocalDate.now().plusDays(5);
            LocalDate end = LocalDate.now().plusDays(3);
            CreateReservationRequest request = new CreateReservationRequest(
                    activeEquipment.getId(), start, end, null
            );

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId()))
                    .thenReturn(Optional.of(activeEquipment));

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("before start date");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects when target equipment does not exist")
        void rejectsMissingEquipment() {
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(999L, start, start.plusDays(1), null);

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(ResourceNotFoundException.class);

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects request for INACTIVE equipment")
        void rejectsInactiveEquipment() {
            Equipment inactive = TestFixtures.equipment(101L, "Old Projector", laptops, ownerOrg, EquipmentStatus.INACTIVE);
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(inactive.getId(), start, start.plusDays(1), null);

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("inactive");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects request for equipment belonging to an inactive organization")
        void rejectsEquipmentOfInactiveOrg() {
            Organization inactiveOwnerOrg = TestFixtures.organization(3L, "Closed School", OrganizationType.SCHOOL, false);
            Equipment equipmentOfInactiveOrg = TestFixtures.equipment(102L, "Camera", laptops, inactiveOwnerOrg, EquipmentStatus.ACTIVE);
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(
                    equipmentOfInactiveOrg.getId(), start, start.plusDays(1), null
            );

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(equipmentOfInactiveOrg.getId()))
                    .thenReturn(Optional.of(equipmentOfInactiveOrg));

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("inactive organization");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects request by inactive user")
        void rejectsInactiveRequester() {
            User inactiveUser = TestFixtures.user(22L, "Inactive", "inactive@city.edu", UserRole.MEMBER, requesterOrg, false);
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(activeEquipment.getId(), start, start, null);

            when(userRepository.findByIdWithOrganization(inactiveUser.getId()))
                    .thenReturn(Optional.of(inactiveUser));

            assertThatThrownBy(() -> reservationService.createReservation(inactiveUser.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects request by active user of inactive organization")
        void rejectsRequesterInInactiveOrg() {
            Organization inactiveReqOrg = TestFixtures.organization(4L, "Suspended Org", OrganizationType.OTHER, false);
            User userInInactiveOrg = TestFixtures.user(23L, "User", "u@suspended.edu", UserRole.MEMBER, inactiveReqOrg, true);
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(activeEquipment.getId(), start, start, null);

            when(userRepository.findByIdWithOrganization(userInInactiveOrg.getId()))
                    .thenReturn(Optional.of(userInInactiveOrg));

            assertThatThrownBy(() -> reservationService.createReservation(userInInactiveOrg.getId(), request))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects request for requester's own organization equipment")
        void rejectsOwnOrganizationEquipment() {
            Equipment ownEquipment = TestFixtures.equipment(103L, "Own Monitor", laptops, requesterOrg, EquipmentStatus.ACTIVE);
            LocalDate start = LocalDate.now().plusDays(1);
            CreateReservationRequest request = new CreateReservationRequest(ownEquipment.getId(), start, start.plusDays(2), null);

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(ownEquipment.getId())).thenReturn(Optional.of(ownEquipment));

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(BusinessRuleException.class)
                    .hasMessageContaining("own organization");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects overlapping PENDING request by the same user")
        void rejectsOverlappingPendingBySameUser() {
            LocalDate start = LocalDate.now().plusDays(3);
            LocalDate end = LocalDate.now().plusDays(6);
            CreateReservationRequest request = new CreateReservationRequest(activeEquipment.getId(), start, end, null);

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), requesterMember.getId(), ReservationStatus.PENDING, start, end))
                    .thenReturn(true);

            assertThatThrownBy(() -> reservationService.createReservation(requesterMember.getId(), request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("overlapping pending");

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("accepts non-overlapping PENDING request by the same user")
        void acceptsNonOverlappingPendingBySameUser() {
            LocalDate start = LocalDate.now().plusDays(10);
            LocalDate end = LocalDate.now().plusDays(12);
            CreateReservationRequest request = new CreateReservationRequest(activeEquipment.getId(), start, end, null);

            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(equipmentRepository.findById(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), requesterMember.getId(), ReservationStatus.PENDING, start, end))
                    .thenReturn(false);
            when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

            ReservationResponse response = reservationService.createReservation(requesterMember.getId(), request);

            assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository).save(any(Reservation.class));
        }

        @Test
        @DisplayName("accepts overlapping PENDING request by a different user")
        void acceptsOverlappingPendingByDifferentUser() {
            LocalDate start = LocalDate.now().plusDays(3);
            LocalDate end = LocalDate.now().plusDays(6);
            CreateReservationRequest request = new CreateReservationRequest(activeEquipment.getId(), start, end, null);

            when(userRepository.findByIdWithOrganization(secondRequesterMember.getId()))
                    .thenReturn(Optional.of(secondRequesterMember));
            when(equipmentRepository.findById(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), secondRequesterMember.getId(), ReservationStatus.PENDING, start, end))
                    .thenReturn(false);
            when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));

            ReservationResponse response = reservationService.createReservation(secondRequesterMember.getId(), request);

            assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
            assertThat(response.requestedByUserId()).isEqualTo(secondRequesterMember.getId());
            verify(reservationRepository).existsOverlappingByEquipmentIdAndRequestedByIdAndStatus(
                    activeEquipment.getId(), secondRequesterMember.getId(), ReservationStatus.PENDING, start, end
            );
        }
    }

    @Nested
    @DisplayName("approveReservation")
    class ApproveReservationTests {

        @Test
        @DisplayName("locks equipment, checks approved overlap, sets APPROVED and decision fields")
        void approvesPendingReservation() {
            LocalDate start = LocalDate.now().plusDays(2);
            LocalDate end = LocalDate.now().plusDays(4);
            Reservation pending = TestFixtures.reservation(50L, activeEquipment, requesterMember, start, end, "Need it");

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndStatus(
                    activeEquipment.getId(), ReservationStatus.APPROVED, start, end))
                    .thenReturn(false);
            when(reservationRepository.save(pending)).thenReturn(pending);

            ReservationResponse response = reservationService.approveReservation(ownerAdmin.getId(), pending.getId());

            assertThat(response.status()).isEqualTo(ReservationStatus.APPROVED);
            assertThat(response.decidedByUserId()).isEqualTo(ownerAdmin.getId());
            assertThat(response.decidedByFullName()).isEqualTo(ownerAdmin.getFullName());
            assertThat(response.decidedAt()).isNotNull();

            var order = inOrder(equipmentRepository, reservationRepository);
            order.verify(equipmentRepository).findByIdForUpdate(activeEquipment.getId());
            order.verify(reservationRepository).existsOverlappingByEquipmentIdAndStatus(
                    activeEquipment.getId(), ReservationStatus.APPROVED, start, end);
            order.verify(reservationRepository).save(pending);
        }

        @Test
        @DisplayName("throws ConflictException and keeps PENDING when overlapping APPROVED reservation exists")
        void rejectsApprovalWithApprovedOverlap() {
            LocalDate start = LocalDate.now().plusDays(2);
            LocalDate end = LocalDate.now().plusDays(4);
            Reservation pending = TestFixtures.reservation(51L, activeEquipment, requesterMember, start, end, null);

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.existsOverlappingByEquipmentIdAndStatus(
                    activeEquipment.getId(), ReservationStatus.APPROVED, start, end))
                    .thenReturn(true);

            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), pending.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("overlaps");

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            assertThat(pending.getDecidedBy()).isNull();
            assertThat(pending.getDecidedAt()).isNull();
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ForbiddenOperationException when admin belongs to wrong organization")
        void rejectsApprovalByWrongOrgAdmin() {
            User otherAdmin = TestFixtures.user(30L, "Other Admin", "admin@other.edu", UserRole.ORG_ADMIN, requesterOrg, true);
            Reservation pending = TestFixtures.reservation(
                    52L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );

            when(userRepository.findByIdWithOrganization(otherAdmin.getId())).thenReturn(Optional.of(otherAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));

            assertThatThrownBy(() -> reservationService.approveReservation(otherAdmin.getId(), pending.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ForbiddenOperationException when MEMBER attempts approval")
        void rejectsApprovalByMember() {
            User ownerMember = TestFixtures.user(11L, "Owner Member", "m@tech.edu", UserRole.MEMBER, ownerOrg, true);
            when(userRepository.findByIdWithOrganization(ownerMember.getId())).thenReturn(Optional.of(ownerMember));

            assertThatThrownBy(() -> reservationService.approveReservation(ownerMember.getId(), 52L))
                    .isInstanceOf(ForbiddenOperationException.class);

            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ConflictException when approving reservation for INACTIVE equipment")
        void rejectsApprovalForInactiveEquipment() {
            Equipment inactive = TestFixtures.equipment(105L, "Broken Laptop", laptops, ownerOrg, EquipmentStatus.INACTIVE);
            Reservation pending = TestFixtures.reservation(
                    53L, inactive, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(inactive.getId())).thenReturn(Optional.of(inactive));

            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), pending.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("inactive equipment");

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            assertThat(pending.getDecidedBy()).isNull();
            assertThat(pending.getDecidedAt()).isNull();
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ConflictException when requester user is inactive")
        void rejectsApprovalWhenRequesterInactive() {
            User inactiveRequester = TestFixtures.user(24L, "Former Member", "former@city.edu", UserRole.MEMBER, requesterOrg, false);
            Reservation pending = TestFixtures.reservation(
                    54L, activeEquipment, inactiveRequester, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));

            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), pending.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("requester");

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ConflictException when requester organization is inactive")
        void rejectsApprovalWhenRequesterOrgInactive() {
            Organization inactiveOrg = TestFixtures.organization(5L, "Closed Org", OrganizationType.SCHOOL, false);
            User requesterFromInactiveOrg = TestFixtures.user(25L, "Member", "m@closed.edu", UserRole.MEMBER, inactiveOrg, true);
            Reservation pending = TestFixtures.reservation(
                    55L, activeEquipment, requesterFromInactiveOrg, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));

            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), pending.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("inactive");

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ConflictException when reservation is already APPROVED or REJECTED")
        void rejectsApprovalOfAlreadyDecidedReservation() {
            Reservation approved = TestFixtures.reservation(
                    56L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );
            approved.approve(ownerAdmin, Instant.now());

            Reservation rejected = TestFixtures.reservation(
                    57L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );
            rejected.reject(ownerAdmin, Instant.now());

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(equipmentRepository.findByIdForUpdate(activeEquipment.getId())).thenReturn(Optional.of(activeEquipment));
            when(reservationRepository.findById(approved.getId())).thenReturn(Optional.of(approved));
            when(reservationRepository.findById(rejected.getId())).thenReturn(Optional.of(rejected));

            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), approved.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("APPROVED");
            assertThatThrownBy(() -> reservationService.approveReservation(ownerAdmin.getId(), rejected.getId()))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("REJECTED");

            verify(reservationRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("rejectReservation")
    class RejectReservationTests {

        @Test
        @DisplayName("sets REJECTED and decision fields for PENDING reservation")
        void rejectsPendingReservation() {
            Reservation pending = TestFixtures.reservation(
                    60L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), null
            );

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(reservationRepository.save(pending)).thenReturn(pending);

            ReservationResponse response = reservationService.rejectReservation(ownerAdmin.getId(), pending.getId());

            assertThat(response.status()).isEqualTo(ReservationStatus.REJECTED);
            assertThat(response.decidedByUserId()).isEqualTo(ownerAdmin.getId());
            assertThat(response.decidedByFullName()).isEqualTo(ownerAdmin.getFullName());
            assertThat(response.decidedAt()).isNotNull();
            verify(reservationRepository).save(pending);
        }

        @Test
        @DisplayName("allows rejecting PENDING reservation even when equipment is INACTIVE")
        void allowsRejectingWhenEquipmentInactive() {
            Equipment inactive = TestFixtures.equipment(106L, "Retired Printer", laptops, ownerOrg, EquipmentStatus.INACTIVE);
            Reservation pending = TestFixtures.reservation(
                    61L, inactive, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), null
            );

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
            when(reservationRepository.save(pending)).thenReturn(pending);

            ReservationResponse response = reservationService.rejectReservation(ownerAdmin.getId(), pending.getId());

            assertThat(response.status()).isEqualTo(ReservationStatus.REJECTED);
            assertThat(response.decidedByUserId()).isEqualTo(ownerAdmin.getId());
            assertThat(response.decidedAt()).isNotNull();
            verify(reservationRepository).save(pending);
        }

        @Test
        @DisplayName("throws ForbiddenOperationException when admin belongs to wrong organization")
        void rejectsRejectionByWrongOrgAdmin() {
            User otherAdmin = TestFixtures.user(31L, "Other Admin", "admin2@other.edu", UserRole.ORG_ADMIN, requesterOrg, true);
            Reservation pending = TestFixtures.reservation(
                    62L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), null
            );

            when(userRepository.findByIdWithOrganization(otherAdmin.getId())).thenReturn(Optional.of(otherAdmin));
            when(reservationRepository.findById(pending.getId())).thenReturn(Optional.of(pending));

            assertThatThrownBy(() -> reservationService.rejectReservation(otherAdmin.getId(), pending.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);

            assertThat(pending.getStatus()).isEqualTo(ReservationStatus.PENDING);
            verify(reservationRepository, never()).save(any());
        }

        @Test
        @DisplayName("throws ConflictException when rejecting already APPROVED or REJECTED reservation")
        void rejectsRejectionOfAlreadyDecidedReservation() {
            Reservation approved = TestFixtures.reservation(
                    63L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );
            approved.approve(ownerAdmin, Instant.now());

            Reservation rejected = TestFixtures.reservation(
                    64L, activeEquipment, requesterMember, LocalDate.now().plusDays(2), LocalDate.now().plusDays(3), null
            );
            rejected.reject(ownerAdmin, Instant.now());

            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findById(approved.getId())).thenReturn(Optional.of(approved));
            when(reservationRepository.findById(rejected.getId())).thenReturn(Optional.of(rejected));

            assertThatThrownBy(() -> reservationService.rejectReservation(ownerAdmin.getId(), approved.getId()))
                    .isInstanceOf(ConflictException.class);
            assertThatThrownBy(() -> reservationService.rejectReservation(ownerAdmin.getId(), rejected.getId()))
                    .isInstanceOf(ConflictException.class);

            verify(reservationRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("queries")
    class QueryTests {

        @Test
        @DisplayName("listMyReservations returns requester's reservations for active user")
        void listsMyReservations() {
            Reservation r = TestFixtures.reservation(
                    70L, activeEquipment, requesterMember, LocalDate.now().plusDays(1), LocalDate.now().plusDays(2), null
            );
            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));
            when(reservationRepository.findByRequestedByIdOrderByCreatedAtDesc(requesterMember.getId()))
                    .thenReturn(List.of(r));

            List<ReservationResponse> result = reservationService.listMyReservations(requesterMember.getId());

            assertThat(result).hasSize(1);
            assertThat(result.getFirst().id()).isEqualTo(70L);
        }

        @Test
        @DisplayName("listMyReservations rejects inactive user")
        void rejectsInactiveUserListingMyReservations() {
            User inactive = TestFixtures.user(26L, "Inactive", "in@city.edu", UserRole.MEMBER, requesterOrg, false);
            when(userRepository.findByIdWithOrganization(inactive.getId())).thenReturn(Optional.of(inactive));

            assertThatThrownBy(() -> reservationService.listMyReservations(inactive.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        @DisplayName("listIncomingReservations returns own org requests for ORG_ADMIN")
        void listsIncomingReservationsForAdmin() {
            Reservation r = TestFixtures.reservation(
                    71L, activeEquipment, requesterMember, LocalDate.now().plusDays(1), LocalDate.now().plusDays(2), null
            );
            when(userRepository.findByIdWithOrganization(ownerAdmin.getId())).thenReturn(Optional.of(ownerAdmin));
            when(reservationRepository.findByEquipmentOrganizationIdOrderByCreatedAtDesc(ownerOrg.getId()))
                    .thenReturn(List.of(r));

            List<ReservationResponse> result = reservationService.listIncomingReservations(ownerAdmin.getId());

            assertThat(result).hasSize(1);
            assertThat(result.getFirst().id()).isEqualTo(71L);
        }

        @Test
        @DisplayName("listIncomingReservations rejects MEMBER")
        void rejectsMemberListingIncomingReservations() {
            when(userRepository.findByIdWithOrganization(requesterMember.getId()))
                    .thenReturn(Optional.of(requesterMember));

            assertThatThrownBy(() -> reservationService.listIncomingReservations(requesterMember.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }
    }

    @Nested
    @DisplayName("domain invariants and overlap boundaries")
    class DomainInvariantTests {

        @Test
        @DisplayName("overlaps treats adjacent boundary dates as overlapping and next-day as non-overlapping")
        void checksInclusiveOverlapBoundaries() {
            LocalDate mar15 = LocalDate.of(2027, 3, 15);
            LocalDate mar20 = LocalDate.of(2027, 3, 20);
            LocalDate mar21 = LocalDate.of(2027, 3, 21);
            LocalDate mar25 = LocalDate.of(2027, 3, 25);

            Reservation existing = TestFixtures.reservation(80L, activeEquipment, requesterMember, mar15, mar20, null);

            // Adjacent boundary: Mar 20 == Mar 20 -> overlap
            assertThat(existing.overlaps(mar20, mar25)).isTrue();
            // Non-adjacent: Mar 21 > Mar 20 -> no overlap
            assertThat(existing.overlaps(mar21, mar25)).isFalse();
            // Full containment
            assertThat(existing.overlaps(LocalDate.of(2027, 3, 16), LocalDate.of(2027, 3, 18))).isTrue();
            // Identical single day
            Reservation singleDay = TestFixtures.reservation(81L, activeEquipment, requesterMember, mar15, mar15, null);
            assertThat(singleDay.overlaps(mar15, mar15)).isTrue();
            assertThat(singleDay.overlaps(mar15.plusDays(1), mar20)).isFalse();
        }

        @Test
        @DisplayName("constructor rejects end date before start date")
        void constructorRejectsInvalidDateRange() {
            LocalDate start = LocalDate.of(2027, 3, 20);
            LocalDate end = LocalDate.of(2027, 3, 19);

            assertThatThrownBy(() -> new Reservation(activeEquipment, requesterMember, start, end, null))
                    .isInstanceOf(BusinessRuleException.class);
        }

        @Test
        @DisplayName("decision field invariants hold on creation, approve, and reject")
        void enforcesDecisionFieldInvariants() {
            LocalDate day = LocalDate.now().plusDays(1);
            Reservation reservation = new Reservation(activeEquipment, requesterMember, day, day, null);

            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
            assertThat(reservation.getDecidedBy()).isNull();
            assertThat(reservation.getDecidedAt()).isNull();

            assertThatThrownBy(() -> reservation.approve(null, Instant.now()))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> reservation.approve(ownerAdmin, null))
                    .isInstanceOf(NullPointerException.class);

            Instant decisionTime = Instant.now();
            reservation.approve(ownerAdmin, decisionTime);

            assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.APPROVED);
            assertThat(reservation.getDecidedBy()).isSameAs(ownerAdmin);
            assertThat(reservation.getDecidedAt()).isEqualTo(decisionTime);

            assertThatThrownBy(() -> reservation.reject(ownerAdmin, Instant.now()))
                    .isInstanceOf(ConflictException.class);
        }
    }
}
