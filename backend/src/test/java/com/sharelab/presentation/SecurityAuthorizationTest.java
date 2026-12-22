package com.sharelab.presentation;

import com.sharelab.TestFixtures;
import com.sharelab.application.AuthService;
import com.sharelab.application.CategoryService;
import com.sharelab.application.EquipmentService;
import com.sharelab.application.OrganizationService;
import com.sharelab.application.ReservationService;
import com.sharelab.application.UserService;
import com.sharelab.config.JwtAuthenticationFilter;
import com.sharelab.config.JwtService;
import com.sharelab.config.SecurityConfig;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.UnauthorizedException;
import com.sharelab.domain.model.EquipmentCondition;
import com.sharelab.domain.model.EquipmentStatus;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.ReservationStatus;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.controller.AuthController;
import com.sharelab.presentation.controller.CategoryController;
import com.sharelab.presentation.controller.EquipmentController;
import com.sharelab.presentation.controller.OrganizationController;
import com.sharelab.presentation.controller.ReservationController;
import com.sharelab.presentation.controller.UserController;
import com.sharelab.presentation.dto.response.CurrentUserResponse;
import com.sharelab.presentation.dto.response.EquipmentResponse;
import com.sharelab.presentation.dto.response.LoginResponse;
import com.sharelab.presentation.dto.response.OrganizationResponse;
import com.sharelab.presentation.dto.response.ReservationResponse;
import com.sharelab.presentation.dto.response.UserResponse;
import com.sharelab.presentation.error.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AuthController.class,
        UserController.class,
        EquipmentController.class,
        ReservationController.class,
        OrganizationController.class,
        CategoryController.class
})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        GlobalExceptionHandler.class
})
@TestPropertySource(properties = {
        "app.jwt.secret=test-security-slice-jwt-secret-key-minimum-32-bytes",
        "app.jwt.expiration-ms=3600000",
        "app.cors.allowed-origins=http://localhost:3000"
})
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private EquipmentService equipmentService;

    @MockitoBean
    private ReservationService reservationService;

    @MockitoBean
    private OrganizationService organizationService;

    @MockitoBean
    private CategoryService categoryService;

    private Organization activeOrg;
    private Organization inactiveOrg;
    private User adminUser;
    private User memberUser;
    private User inactiveUser;
    private User userInInactiveOrg;

    private String adminToken;
    private String memberToken;

    @BeforeEach
    void setUp() {
        activeOrg = TestFixtures.organization(1L, "Tech University", OrganizationType.UNIVERSITY, true);
        inactiveOrg = TestFixtures.organization(2L, "Closed School", OrganizationType.SCHOOL, false);
        adminUser = TestFixtures.user(10L, "Admin User", "admin@tech.edu", UserRole.ORG_ADMIN, activeOrg, true);
        memberUser = TestFixtures.user(20L, "Member User", "member@tech.edu", UserRole.MEMBER, activeOrg, true);
        inactiveUser = TestFixtures.user(30L, "Inactive User", "inactive@tech.edu", UserRole.MEMBER, activeOrg, false);
        userInInactiveOrg = TestFixtures.user(40L, "OrgClosed User", "user@closed.edu", UserRole.MEMBER, inactiveOrg, true);

        adminToken = jwtService.generateToken(adminUser);
        memberToken = jwtService.generateToken(memberUser);

        when(userRepository.findByIdWithOrganization(adminUser.getId())).thenReturn(Optional.of(adminUser));
        when(userRepository.findByIdWithOrganization(memberUser.getId())).thenReturn(Optional.of(memberUser));
        when(userRepository.findByIdWithOrganization(inactiveUser.getId())).thenReturn(Optional.of(inactiveUser));
        when(userRepository.findByIdWithOrganization(userInInactiveOrg.getId())).thenReturn(Optional.of(userInInactiveOrg));
    }

    @Test
    @DisplayName("unauthenticated requests to protected endpoints return 401 JSON error")
    void unauthenticatedRequestsReturn401() throws Exception {
        for (String path : List.of(
                "/api/auth/me",
                "/api/equipment",
                "/api/categories",
                "/api/organizations",
                "/api/users",
                "/api/reservations/my"
        )) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.error").value("Unauthorized"))
                    .andExpect(jsonPath("$.path").value(path));
        }
    }

    @Test
    @DisplayName("malformed and tampered JWTs are rejected with 401")
    void invalidJwtReturns401() throws Exception {
        String tampered = adminToken.substring(0, adminToken.length() - 2) + "zz";

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer malformed.jwt.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("public login endpoint handles success (200), bad credentials (401), and inactive account (403)")
    void loginEndpointBehaviors() throws Exception {
        LoginResponse loginResponse = new LoginResponse(
                adminToken, "Bearer", 3600L, CurrentUserResponse.from(adminUser)
        );
        when(authService.login("admin@tech.edu", "Password123")).thenReturn(loginResponse);
        when(authService.login("bad@tech.edu", "WrongPass")).thenThrow(new UnauthorizedException("Invalid email or password."));
        when(authService.login("inactive@tech.edu", "Password123"))
                .thenThrow(new ForbiddenOperationException("Your user account is inactive."));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@tech.edu\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value(adminToken))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad@tech.edu\",\"password\":\"WrongPass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inactive@tech.edu\",\"password\":\"Password123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("public registration paths are denied")
    void publicRegistrationPathsAreDenied() throws Exception {
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"attacker@x.com\",\"password\":\"Password123\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"attacker@x.com\",\"password\":\"Password123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("valid JWT for inactive user or inactive organization is immediately rejected with 401")
    void inactiveUserOrOrgTokenRejectedWith401() throws Exception {
        String inactiveUserToken = jwtService.generateToken(inactiveUser);
        String inactiveOrgToken = jwtService.generateToken(userInInactiveOrg);

        mockMvc.perform(get("/api/equipment").header(HttpHeaders.AUTHORIZATION, "Bearer " + inactiveUserToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/equipment").header(HttpHeaders.AUTHORIZATION, "Bearer " + inactiveOrgToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verify(equipmentService, never()).searchActiveEquipment(any());
    }

    @Test
    @DisplayName("ORG_ADMIN can access all ORG_ADMIN endpoints")
    void orgAdminCanAccessAdminEndpoints() throws Exception {
        UserResponse userResp = UserResponse.from(memberUser);
        OrganizationResponse orgResp = OrganizationResponse.from(activeOrg);
        EquipmentResponse eqResp = new EquipmentResponse(
                100L, "Laptop", "Desc", "M1", EquipmentCondition.GOOD,
                EquipmentStatus.ACTIVE, 1L, "Laptops", 1L, "Tech University",
                OrganizationType.UNIVERSITY, Instant.now()
        );
        ReservationResponse resResp = new ReservationResponse(
                50L, 100L, "Laptop", "M1", EquipmentStatus.ACTIVE,
                1L, "Tech University", 20L, "Member User", "member@tech.edu",
                2L, "Other School", LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                ReservationStatus.APPROVED, null, Instant.now(), 10L, "Admin User", Instant.now()
        );

        when(userService.listOwnOrganizationUsers(adminUser.getId())).thenReturn(List.of(userResp));
        when(userService.createMember(eq(adminUser.getId()), any())).thenReturn(userResp);
        when(userService.deactivateMember(adminUser.getId(), 20L)).thenReturn(userResp);
        when(userService.reactivateMember(adminUser.getId(), 20L)).thenReturn(userResp);
        when(organizationService.getOwnOrganization(adminUser.getId())).thenReturn(orgResp);
        when(organizationService.updateOwnOrganization(eq(adminUser.getId()), any())).thenReturn(orgResp);
        when(equipmentService.listOwnOrganizationEquipment(adminUser.getId())).thenReturn(List.of(eqResp));
        when(equipmentService.updateEquipment(eq(adminUser.getId()), eq(100L), any())).thenReturn(eqResp);
        when(equipmentService.deactivateEquipment(adminUser.getId(), 100L)).thenReturn(eqResp);
        when(equipmentService.reactivateEquipment(adminUser.getId(), 100L)).thenReturn(eqResp);
        when(reservationService.listIncomingReservations(adminUser.getId())).thenReturn(List.of(resResp));
        when(reservationService.approveReservation(adminUser.getId(), 50L)).thenReturn(resResp);
        when(reservationService.rejectReservation(adminUser.getId(), 50L)).thenReturn(resResp);

        String auth = "Bearer " + adminToken;
        String memberJson = "{\"fullName\":\"New Member\",\"email\":\"new@tech.edu\",\"password\":\"Password123\"}";
        String orgJson = "{\"name\":\"Tech Univ\",\"type\":\"UNIVERSITY\",\"address\":\"1 St\",\"contactEmail\":\"c@tech.edu\"}";
        String equipmentJson = "{\"name\":\"Laptop\",\"description\":\"Good\",\"model\":\"X1\",\"condition\":\"GOOD\",\"categoryId\":1}";

        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(post("/api/users").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(memberJson)).andExpect(status().isCreated());
        mockMvc.perform(patch("/api/users/20/deactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/users/20/reactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/organizations/me").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(put("/api/organizations/me").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(orgJson)).andExpect(status().isOk());
        mockMvc.perform(get("/api/equipment/mine").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(put("/api/equipment/100").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(equipmentJson)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/equipment/100/deactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(patch("/api/equipment/100/reactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/reservations/incoming").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(post("/api/reservations/50/approve").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(post("/api/reservations/50/reject").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("MEMBER can access all member-allowed endpoints")
    void memberCanAccessAllowedEndpoints() throws Exception {
        EquipmentResponse eqResp = new EquipmentResponse(
                100L, "Laptop", "Desc", "M1", EquipmentCondition.GOOD,
                EquipmentStatus.ACTIVE, 1L, "Laptops", 1L, "Tech University",
                OrganizationType.UNIVERSITY, Instant.now()
        );
        ReservationResponse resResp = new ReservationResponse(
                50L, 100L, "Laptop", "M1", EquipmentStatus.ACTIVE,
                2L, "Other School", 20L, "Member User", "member@tech.edu",
                1L, "Tech University", LocalDate.now().plusDays(1), LocalDate.now().plusDays(2),
                ReservationStatus.PENDING, null, Instant.now(), null, null, null
        );

        when(authService.getCurrentUser(memberUser.getId())).thenReturn(CurrentUserResponse.from(memberUser));
        when(categoryService.listAll()).thenReturn(List.of());
        when(organizationService.listActiveOrganizations()).thenReturn(List.of());
        when(equipmentService.searchActiveEquipment(any())).thenReturn(List.of(eqResp));
        when(equipmentService.getEquipmentById(memberUser.getId(), 100L)).thenReturn(eqResp);
        when(equipmentService.createEquipment(eq(memberUser.getId()), any())).thenReturn(eqResp);
        when(reservationService.createReservation(eq(memberUser.getId()), any())).thenReturn(resResp);
        when(reservationService.listMyReservations(memberUser.getId())).thenReturn(List.of(resResp));

        String auth = "Bearer " + memberToken;
        String equipmentJson = "{\"name\":\"Laptop\",\"description\":\"Good\",\"model\":\"X1\",\"condition\":\"GOOD\",\"categoryId\":1}";
        String reservationJson = String.format(
                "{\"equipmentId\":100,\"startDate\":\"%s\",\"endDate\":\"%s\"}",
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(2)
        );

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/organizations").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/equipment").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/equipment/100").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
        mockMvc.perform(post("/api/equipment").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(equipmentJson)).andExpect(status().isCreated());
        mockMvc.perform(post("/api/reservations").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(reservationJson)).andExpect(status().isCreated());
        mockMvc.perform(get("/api/reservations/my").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("MEMBER is denied every ORG_ADMIN-only endpoint with 403 and service is never called")
    void memberDeniedAllAdminEndpoints() throws Exception {
        String auth = "Bearer " + memberToken;
        String memberJson = "{\"fullName\":\"Escalated\",\"email\":\"esc@tech.edu\",\"password\":\"Password123\"}";
        String orgJson = "{\"name\":\"Tech Univ\",\"type\":\"UNIVERSITY\",\"address\":\"1 St\",\"contactEmail\":\"c@tech.edu\"}";
        String equipmentJson = "{\"name\":\"Laptop\",\"description\":\"Good\",\"model\":\"X1\",\"condition\":\"GOOD\",\"categoryId\":1}";

        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(memberJson)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/20/deactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/20/reactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/organizations/me").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/organizations/me").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(orgJson)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/equipment/mine").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/equipment/100").header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON).content(equipmentJson)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/equipment/100/deactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/equipment/100/reactivate").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reservations/incoming").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/reservations/50/approve").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/reservations/50/reject").header(HttpHeaders.AUTHORIZATION, auth)).andExpect(status().isForbidden());

        verify(userService, never()).listOwnOrganizationUsers(any());
        verify(userService, never()).createMember(any(), any());
        verify(organizationService, never()).getOwnOrganization(any());
        verify(organizationService, never()).updateOwnOrganization(any(), any());
        verify(equipmentService, never()).listOwnOrganizationEquipment(any());
        verify(equipmentService, never()).updateEquipment(any(), any(), any());
        verify(equipmentService, never()).deactivateEquipment(any(), any());
        verify(equipmentService, never()).reactivateEquipment(any(), any());
        verify(reservationService, never()).listIncomingReservations(any());
        verify(reservationService, never()).approveReservation(any(), any());
        verify(reservationService, never()).rejectReservation(any(), any());
    }

    @Test
    @DisplayName("cross-organization equipment and reservation actions return 403 JSON error")
    void crossOrgOperationsReturn403() throws Exception {
        String auth = "Bearer " + adminToken;
        String equipmentJson = "{\"name\":\"Laptop\",\"description\":\"Good\",\"model\":\"X1\",\"condition\":\"GOOD\",\"categoryId\":1}";

        when(equipmentService.updateEquipment(eq(adminUser.getId()), eq(999L), any()))
                .thenThrow(new ForbiddenOperationException("Cross-org denied"));
        when(equipmentService.deactivateEquipment(adminUser.getId(), 999L))
                .thenThrow(new ForbiddenOperationException("Cross-org denied"));
        when(reservationService.approveReservation(adminUser.getId(), 888L))
                .thenThrow(new ForbiddenOperationException("Cross-org denied"));
        when(reservationService.rejectReservation(adminUser.getId(), 888L))
                .thenThrow(new ForbiddenOperationException("Cross-org denied"));

        mockMvc.perform(put("/api/equipment/999").header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content(equipmentJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(patch("/api/equipment/999/deactivate").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/reservations/888/approve").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/reservations/888/reject").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("role escalation attempts are blocked for MEMBER and ignored for ORG_ADMIN")
    void roleEscalationAttemptsBlockedOrIgnored() throws Exception {
        String payloadWithAdminRole = """
                {"fullName":"Escalate Me","email":"esc@tech.edu","password":"Password123","role":"ORG_ADMIN","organizationId":999}
                """;

        // MEMBER attempting to create ORG_ADMIN -> 403 and service never invoked
        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAdminRole))
                .andExpect(status().isForbidden());
        verify(userService, never()).createMember(any(), any());

        // ORG_ADMIN passing role=ORG_ADMIN -> extra fields ignored, response stays MEMBER
        User createdMember = TestFixtures.user(99L, "Escalate Me", "esc@tech.edu", UserRole.MEMBER, activeOrg, true);
        when(userService.createMember(eq(adminUser.getId()), any())).thenReturn(UserResponse.from(createdMember));

        mockMvc.perform(post("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithAdminRole))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.organizationId").value(activeOrg.getId()));
    }

    @Test
    @DisplayName("token claiming ORG_ADMIN for a DB MEMBER user is denied with 403 because filter trusts DB role")
    void forgedRoleClaimCannotEscalatePrivileges() throws Exception {
        User fakeAdminWithMemberId = TestFixtures.user(
                memberUser.getId(), memberUser.getFullName(), memberUser.getEmail(),
                UserRole.ORG_ADMIN, activeOrg, true
        );
        String tokenWithElevatedClaim = jwtService.generateToken(fakeAdminWithMemberId);

        // DB still reports memberUser as MEMBER
        mockMvc.perform(get("/api/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenWithElevatedClaim))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verify(userService, never()).listOwnOrganizationUsers(any());
    }
}
