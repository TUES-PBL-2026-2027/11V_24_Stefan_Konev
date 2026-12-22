package com.sharelab.application;

import com.sharelab.TestFixtures;
import com.sharelab.config.JwtService;
import com.sharelab.domain.exception.ForbiddenOperationException;
import com.sharelab.domain.exception.UnauthorizedException;
import com.sharelab.domain.model.Organization;
import com.sharelab.domain.model.OrganizationType;
import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import com.sharelab.domain.repository.UserRepository;
import com.sharelab.presentation.dto.response.CurrentUserResponse;
import com.sharelab.presentation.dto.response.LoginResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String TEST_SECRET = "test-sharelab-jwt-secret-key-at-least-32-bytes-long";
    private static final long EXPIRATION_MS = 3_600_000L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private JwtService jwtService;
    private AuthService authService;

    private Organization activeOrg;
    private User activeUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(TEST_SECRET, EXPIRATION_MS);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
        activeOrg = TestFixtures.organization(1L, "Tech University", OrganizationType.UNIVERSITY, true);
        activeUser = TestFixtures.user(10L, "Alice Admin", "alice@tech.edu", UserRole.ORG_ADMIN, activeOrg, true);
    }

    @Nested
    @DisplayName("login")
    class LoginTests {

        @Test
        @DisplayName("authenticates active user of active org and returns signed JWT and profile")
        void logsInActiveUser() {
            when(userRepository.findByEmailIgnoreCase("alice@tech.edu")).thenReturn(Optional.of(activeUser));
            when(passwordEncoder.matches("CorrectPass!", activeUser.getPasswordHash())).thenReturn(true);

            LoginResponse response = authService.login("  ALICE@TECH.EDU  ", "CorrectPass!");

            assertThat(response.accessToken()).isNotBlank();
            assertThat(response.tokenType()).isEqualTo("Bearer");
            assertThat(response.expiresIn()).isEqualTo(3600L);
            assertThat(response.user().id()).isEqualTo(activeUser.getId());
            assertThat(response.user().email()).isEqualTo("alice@tech.edu");
            assertThat(response.user().role()).isEqualTo(UserRole.ORG_ADMIN);
            assertThat(jwtService.extractUserId(response.accessToken())).contains(activeUser.getId());
        }

        @Test
        @DisplayName("throws UnauthorizedException for unknown email or wrong password")
        void rejectsBadCredentials() {
            when(userRepository.findByEmailIgnoreCase("unknown@tech.edu")).thenReturn(Optional.empty());
            when(userRepository.findByEmailIgnoreCase("alice@tech.edu")).thenReturn(Optional.of(activeUser));
            when(passwordEncoder.matches("WrongPass", activeUser.getPasswordHash())).thenReturn(false);

            assertThatThrownBy(() -> authService.login("unknown@tech.edu", "AnyPass"))
                    .isInstanceOf(UnauthorizedException.class);
            assertThatThrownBy(() -> authService.login("alice@tech.edu", "WrongPass"))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("throws ForbiddenOperationException for inactive user")
        void rejectsInactiveUser() {
            User inactiveUser = TestFixtures.user(11L, "Inactive", "in@tech.edu", UserRole.MEMBER, activeOrg, false);
            when(userRepository.findByEmailIgnoreCase("in@tech.edu")).thenReturn(Optional.of(inactiveUser));
            when(passwordEncoder.matches("CorrectPass!", inactiveUser.getPasswordHash())).thenReturn(true);

            assertThatThrownBy(() -> authService.login("in@tech.edu", "CorrectPass!"))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("inactive");
        }

        @Test
        @DisplayName("throws ForbiddenOperationException for active user of inactive organization")
        void rejectsInactiveOrganization() {
            Organization inactiveOrg = TestFixtures.organization(2L, "Closed School", OrganizationType.SCHOOL, false);
            User userInInactiveOrg = TestFixtures.user(12L, "Member", "m@closed.edu", UserRole.MEMBER, inactiveOrg, true);
            when(userRepository.findByEmailIgnoreCase("m@closed.edu")).thenReturn(Optional.of(userInInactiveOrg));
            when(passwordEncoder.matches("CorrectPass!", userInInactiveOrg.getPasswordHash())).thenReturn(true);

            assertThatThrownBy(() -> authService.login("m@closed.edu", "CorrectPass!"))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("organization is inactive");
        }
    }

    @Nested
    @DisplayName("getCurrentUser")
    class CurrentUserTests {

        @Test
        @DisplayName("returns CurrentUserResponse for active user of active organization")
        void returnsCurrentUser() {
            when(userRepository.findByIdWithOrganization(activeUser.getId())).thenReturn(Optional.of(activeUser));

            CurrentUserResponse response = authService.getCurrentUser(activeUser.getId());

            assertThat(response.id()).isEqualTo(activeUser.getId());
            assertThat(response.organizationId()).isEqualTo(activeOrg.getId());
        }

        @Test
        @DisplayName("rejects inactive user or user in inactive organization")
        void rejectsInactiveAccountOrOrg() {
            User inactiveUser = TestFixtures.user(11L, "Inactive", "in@tech.edu", UserRole.MEMBER, activeOrg, false);
            Organization inactiveOrg = TestFixtures.organization(2L, "Closed", OrganizationType.SCHOOL, false);
            User userInInactiveOrg = TestFixtures.user(12L, "User", "u@closed.edu", UserRole.MEMBER, inactiveOrg, true);

            when(userRepository.findByIdWithOrganization(inactiveUser.getId())).thenReturn(Optional.of(inactiveUser));
            when(userRepository.findByIdWithOrganization(userInInactiveOrg.getId())).thenReturn(Optional.of(userInInactiveOrg));

            assertThatThrownBy(() -> authService.getCurrentUser(inactiveUser.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
            assertThatThrownBy(() -> authService.getCurrentUser(userInInactiveOrg.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }
    }

    @Nested
    @DisplayName("JwtService")
    class JwtServiceTests {

        @Test
        @DisplayName("generates valid HS256 token and extracts matching userId")
        void generatesAndParsesToken() {
            String token = jwtService.generateToken(activeUser);

            assertThat(jwtService.extractUserId(token)).contains(activeUser.getId());
            assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600L);
        }

        @Test
        @DisplayName("rejects tampered, malformed, and differently signed tokens")
        void rejectsInvalidTokens() {
            String validToken = jwtService.generateToken(activeUser);
            String tamperedToken = validToken.substring(0, validToken.length() - 2) + "xx";
            JwtService otherKeyService = new JwtService(
                    "another-completely-different-secret-key-min-32-bytes", EXPIRATION_MS
            );
            String otherKeyToken = otherKeyService.generateToken(activeUser);

            assertThat(jwtService.extractUserId(tamperedToken)).isEmpty();
            assertThat(jwtService.extractUserId("not.a.valid.jwt")).isEmpty();
            assertThat(jwtService.extractUserId(otherKeyToken)).isEmpty();
        }

        @Test
        @DisplayName("constructor validates secret length and positive expiration")
        void validatesConstructorArguments() {
            assertThatThrownBy(() -> new JwtService("   ", EXPIRATION_MS))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new JwtService("too-short-secret", EXPIRATION_MS))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new JwtService(TEST_SECRET, 0L))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new JwtService(TEST_SECRET, -100L))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
