package com.sharelab.application;

import com.sharelab.TestFixtures;
import com.sharelab.domain.exception.ConflictException;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.request.CreateMemberRequest;
import com.sharelab.presentation.dto.response.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private Organization orgA;
    private Organization orgB;
    private User adminA;
    private User memberA;
    private User memberB;
    private User adminB;

    @BeforeEach
    void setUp() {
        orgA = TestFixtures.organization(1L, "Org A", OrganizationType.UNIVERSITY, true);
        orgB = TestFixtures.organization(2L, "Org B", OrganizationType.SCHOOL, true);
        adminA = TestFixtures.user(10L, "Admin A", "admin@orga.edu", UserRole.ORG_ADMIN, orgA, true);
        memberA = TestFixtures.user(11L, "Member A", "member@orga.edu", UserRole.MEMBER, orgA, true);
        memberB = TestFixtures.user(21L, "Member B", "member@orgb.edu", UserRole.MEMBER, orgB, true);
        adminB = TestFixtures.user(20L, "Admin B", "admin@orgb.edu", UserRole.ORG_ADMIN, orgB, true);
    }

    @Test
    @DisplayName("createMember normalizes email, hashes password, forces MEMBER role and own org")
    void createsMemberAccount() {
        CreateMemberRequest request = new CreateMemberRequest("  New Member  ", "  New.User@OrgA.EDU  ", "StrongPass123");

        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.existsByEmailIgnoreCase("new.user@orga.edu")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("$2a$10$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 50L);
            ReflectionTestUtils.setField(u, "createdAt", TestFixtures.DEFAULT_TIMESTAMP);
            return u;
        });

        UserResponse response = userService.createMember(adminA.getId(), request);

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.fullName()).isEqualTo("New Member");
        assertThat(response.email()).isEqualTo("new.user@orga.edu");
        assertThat(response.role()).isEqualTo(UserRole.MEMBER);
        assertThat(response.organizationId()).isEqualTo(orgA.getId());
        assertThat(response.active()).isTrue();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("$2a$10$encoded");
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.MEMBER);
    }

    @Test
    @DisplayName("createMember rejects duplicate email case-insensitively")
    void rejectsDuplicateEmail() {
        CreateMemberRequest request = new CreateMemberRequest("Dup", "MEMBER@ORGA.EDU", "StrongPass123");

        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.existsByEmailIgnoreCase("member@orga.edu")).thenReturn(true);

        assertThatThrownBy(() -> userService.createMember(adminA.getId(), request))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createMember rejects MEMBER caller and inactive admin/org")
    void rejectsUnauthorizedCreateMember() {
        CreateMemberRequest request = new CreateMemberRequest("Test", "t@orga.edu", "StrongPass123");
        User inactiveAdmin = TestFixtures.user(12L, "Inactive Admin", "ina@orga.edu", UserRole.ORG_ADMIN, orgA, false);
        Organization inactiveOrg = TestFixtures.organization(3L, "Closed", OrganizationType.OTHER, false);
        User adminOfInactiveOrg = TestFixtures.user(13L, "Admin", "a@closed.edu", UserRole.ORG_ADMIN, inactiveOrg, true);

        when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
        when(userRepository.findByIdWithOrganization(inactiveAdmin.getId())).thenReturn(Optional.of(inactiveAdmin));
        when(userRepository.findByIdWithOrganization(adminOfInactiveOrg.getId())).thenReturn(Optional.of(adminOfInactiveOrg));

        assertThatThrownBy(() -> userService.createMember(memberA.getId(), request))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> userService.createMember(inactiveAdmin.getId(), request))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> userService.createMember(adminOfInactiveOrg.getId(), request))
                .isInstanceOf(ForbiddenOperationException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("listOwnOrganizationUsers returns own org users for ORG_ADMIN and rejects MEMBER")
    void listsOwnOrgUsers() {
        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
        when(userRepository.findByOrganizationId(orgA.getId())).thenReturn(List.of(adminA, memberA));

        List<UserResponse> users = userService.listOwnOrganizationUsers(adminA.getId());

        assertThat(users).extracting(UserResponse::id).containsExactly(adminA.getId(), memberA.getId());
        assertThatThrownBy(() -> userService.listOwnOrganizationUsers(memberA.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    @DisplayName("deactivateMember and reactivateMember toggle own org MEMBER status")
    void togglesOwnOrgMemberActiveStatus() {
        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.findByIdWithOrganization(memberA.getId())).thenReturn(Optional.of(memberA));
        when(userRepository.save(memberA)).thenReturn(memberA);

        UserResponse deactivated = userService.deactivateMember(adminA.getId(), memberA.getId());
        assertThat(deactivated.active()).isFalse();

        UserResponse reactivated = userService.reactivateMember(adminA.getId(), memberA.getId());
        assertThat(reactivated.active()).isTrue();
    }

    @Test
    @DisplayName("ORG_ADMIN cannot deactivate or reactivate self")
    void rejectsSelfDeactivateAndReactivate() {
        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));

        assertThatThrownBy(() -> userService.deactivateMember(adminA.getId(), adminA.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> userService.reactivateMember(adminA.getId(), adminA.getId()))
                .isInstanceOf(ForbiddenOperationException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("ORG_ADMIN cannot deactivate or reactivate users in another organization")
    void rejectsCrossOrgDeactivateAndReactivate() {
        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.findByIdWithOrganization(memberB.getId())).thenReturn(Optional.of(memberB));

        assertThatThrownBy(() -> userService.deactivateMember(adminA.getId(), memberB.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> userService.reactivateMember(adminA.getId(), memberB.getId()))
                .isInstanceOf(ForbiddenOperationException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("ORG_ADMIN cannot deactivate or reactivate another ORG_ADMIN account")
    void rejectsManagingOrgAdminAccount() {
        when(userRepository.findByIdWithOrganization(adminA.getId())).thenReturn(Optional.of(adminA));
        when(userRepository.findByIdWithOrganization(adminB.getId())).thenReturn(Optional.of(adminB));

        assertThatThrownBy(() -> userService.deactivateMember(adminA.getId(), adminB.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> userService.reactivateMember(adminA.getId(), adminB.getId()))
                .isInstanceOf(ForbiddenOperationException.class);

        verify(userRepository, never()).save(any());
    }
}
