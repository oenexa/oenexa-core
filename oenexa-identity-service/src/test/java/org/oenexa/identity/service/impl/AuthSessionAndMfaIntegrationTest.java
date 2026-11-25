package org.oenexa.identity.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.util.TotpUtils;
import org.oenexa.identity.dto.request.LoginRequest;
import org.oenexa.identity.dto.request.RegisterRequest;
import org.oenexa.identity.dto.response.LoginResponse;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.entity.UserSessionEntity;
import org.oenexa.identity.repository.LoginAuditRepository;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.repository.UserSessionRepository;
import org.oenexa.identity.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AuthServiceImpl Login, MFA TOTP & Session Lifecycle Integration Test Suite")
class AuthSessionAndMfaIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private IdentityMfaAndSessionService sessionMfaService;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Autowired
    private org.oenexa.identity.service.NotificationService identityNotificationService;

    @Autowired
    private org.oenexa.security.jwt.JwtTokenProvider jwtTokenProvider;

    @Autowired
    private org.oenexa.security.jwt.JwtProperties jwtProperties;

    @Autowired
    private org.oenexa.identity.kafka.producer.IdentityEventProducer identityEventProducer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LoginAuditRepository loginAuditRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @BeforeEach
    void setUp() {
        userSessionRepository.deleteAll();
        loginAuditRepository.deleteAll();
        userRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        userSessionRepository.deleteAll();
        loginAuditRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Given registered user with multi-role string, When login succeeds, Then create session and JWT claims")
    void shouldLoginSuccessfullyAndCreateSession() {
        // Given
        authService.register(new RegisterRequest("Bob", "Jones", "bob@example.com", "Password123!"));
        UserEntity bob = userRepository.findByEmail("bob@example.com").orElseThrow();
        bob.setRoles("ROLE_USER, ROLE_TRADER, , ROLE_ADMIN");
        userRepository.save(bob);

        // When
        LoginResponse response = authService.login(
                new LoginRequest("bob@example.com", "Password123!", null, "test-device", "192.168.1.100"));

        // Then
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.mfaRequired()).isFalse();
        assertThat(loginAuditRepository.findByUserIdOrderByCreatedAtDesc(bob.getId())).isNotEmpty();
        assertThat(userSessionRepository.findBySessionToken(response.refreshToken())).isPresent();
    }

    @Test
    @DisplayName("Given bad passwords, suspended user, or missing user, When login attempted, Then enforce lockout and status checks")
    void shouldEnforceLockoutAndAccountStatusOnLogin() {
        // Missing user
        assertThrows(BusinessException.class, () -> authService.login(new LoginRequest("missing@example.com", "Password123!")));
        assertThrows(BusinessException.class, () -> authService.login(new LoginRequest(null, "Password123!")));

        // 5 failures lock user
        authService.register(new RegisterRequest("Lock", "Target", "lock@example.com", "Password123!"));
        UserEntity u = userRepository.findByEmail("lock@example.com").orElseThrow();
        u.setFailedLoginCount(null);
        userRepository.save(u);
        for (int i = 0; i < 5; i++) {
            assertThrows(BusinessException.class, () -> authService.login(new LoginRequest("lock@example.com", "Wrong!")));
        }
        BusinessException lockedEx = assertThrows(BusinessException.class,
                () -> authService.login(new LoginRequest("lock@example.com", "Password123!")));
        assertThat(lockedEx.getMessage()).contains("temporarily locked");

        // Expired lockout unlocks automatically
        UserEntity locked = userRepository.findByEmail("lock@example.com").orElseThrow();
        locked.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        locked.setRoles("   ");
        userRepository.save(locked);
        assertThat(authService.login(new LoginRequest("lock@example.com", "Password123!")).accessToken()).isNotBlank();

        // Non-active statuses fail
        UserEntity dave = userRepository.findByEmail("lock@example.com").orElseThrow();
        dave.setAccountStatus("SUSPENDED");
        userRepository.save(dave);
        assertThrows(BusinessException.class, () -> authService.login(new LoginRequest("lock@example.com", "Password123!")));
        dave.setAccountStatus("CLOSED");
        dave.setRoles(null);
        userRepository.save(dave);
        assertThrows(BusinessException.class, () -> authService.login(new LoginRequest("lock@example.com", "Password123!")));
    }

    @Test
    @DisplayName("Given user with MFA TOTP workflow, When verified and logged in with RFC 6238 TOTP, Then succeed and reject bogus codes")
    void shouldEnforceRealTotpMfaFlows() {
        // Given
        RegisterResponse reg = authService.register(
                new RegisterRequest("Karen", "King", "karen@example.com", "Password123!"));

        assertThrows(BusinessException.class, () -> authService.enableMfa("nonexistent-uuid"));
        assertThrows(BusinessException.class, () -> authService.verifyMfa("nonexistent-uuid", "123456"));
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), "123456"));

        authService.enableMfa(reg.uuid());
        String mfaSecret = userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaSecret();
        assertThat(mfaSecret).isNotBlank();
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), "999999"));
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), null));

        // Verify with genuine RFC 6238 TOTP
        String enrollCode = TotpUtils.generateTotp(mfaSecret, Instant.now().getEpochSecond());
        authService.verifyMfa(reg.uuid(), enrollCode);
        assertThat(userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaEnabled()).isTrue();

        // Challenge when missing/blank TOTP
        LoginResponse challenge1 = authService.login(new LoginRequest("karen@example.com", "Password123!"));
        LoginResponse challenge2 = authService.login(new LoginRequest("karen@example.com", "Password123!", "  ", null, null));
        assertThat(challenge1.mfaRequired()).isTrue();
        assertThat(challenge1.mfaToken()).startsWith("mfa-challenge-");
        assertThat(challenge2.mfaRequired()).isTrue();

        // Reject invalid TOTP
        assertThrows(BusinessException.class,
                () -> authService.login(new LoginRequest("karen@example.com", "Password123!", "999999", null, null)));

        // Login succeeds with valid TOTP
        String loginCode = TotpUtils.generateTotp(mfaSecret, Instant.now().getEpochSecond());
        LoginResponse verified = authService.login(
                new LoginRequest("karen@example.com", "Password123!", loginCode, "device-x", "127.0.0.1"));
        assertThat(verified.mfaRequired()).isFalse();
        assertThat(verified.accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("Given refresh token and active session, When refreshed, deactivated via logout, or account locked, Then enforce session state")
    void shouldEnforceRefreshAndLogoutSessionStates() {
        // Given
        authService.register(new RegisterRequest("Noah", "Baker", "noah@example.com", "Password123!"));
        LoginResponse loginRes = authService.login(new LoginRequest("noah@example.com", "Password123!"));

        // When: refresh active session
        LoginResponse refreshRes = authService.refreshToken(loginRes.refreshToken());
        assertThat(refreshRes.accessToken()).isNotBlank();

        // Invalid token & inactive account
        assertThrows(BusinessException.class, () -> authService.refreshToken("invalid.jwt.token"));

        UserEntity noah = userRepository.findByEmail("noah@example.com").orElseThrow();
        noah.setAccountStatus("LOCKED");
        userRepository.save(noah);
        assertThrows(BusinessException.class, () -> authService.refreshToken(loginRes.refreshToken()));

        noah.setAccountStatus("ACTIVE");
        userRepository.save(noah);

        // When: logout revokes session -> refresh must subsequently fail
        authService.logout("Bearer " + loginRes.refreshToken());
        Optional<UserSessionEntity> sessionAfter = userSessionRepository.findBySessionToken(loginRes.refreshToken());
        assertThat(sessionAfter).isPresent();
        assertThat(sessionAfter.get().getIsActive()).isFalse();
        assertThrows(BusinessException.class, () -> authService.refreshToken(loginRes.refreshToken()));

        // Logout no-ops on missing token strings & deleted user rejected on refresh
        authService.logout("raw-token-without-bearer");
        authService.logout(null);
        authService.logout("   ");

        authService.register(new RegisterRequest("Peter", "Pan", "peter@example.com", "Password123!"));
        LoginResponse peterLogin = authService.login(new LoginRequest("peter@example.com", "Password123!"));
        userRepository.delete(userRepository.findByEmail("peter@example.com").orElseThrow());
        assertThrows(BusinessException.class, () -> authService.refreshToken(peterLogin.refreshToken()));
    }

    @Test
    @DisplayName("Given legacy constructor and edge-case UserEntity attributes, When building principals, Then cover status, null tier, and empty roles")
    void shouldCoverLegacyConstructorAndPrincipalMappingBranches() {
        // Given
        AuthServiceImpl directSvc = new AuthServiceImpl(
                userRepository,
                loginAuditRepository,
                userSessionRepository,
                passwordEncoder,
                identityNotificationService,
                jwtTokenProvider,
                jwtProperties,
                identityEventProducer
        );
        UserEntity user = UserEntity.builder()
                .id(42L)
                .uuid("uuid-42")
                .email("edge@example.com")
                .passwordHash("hash")
                .firstName("Edge")
                .lastName("Case")
                .roles(", ,")
                .accountTier(null)
                .accountStatus("LOCKED")
                .build();

        // When / Then
        assertThat(directSvc).isNotNull();
        var lockedPrincipal = sessionMfaService.buildUserPrincipal(user, false);
        assertThat(lockedPrincipal.getKycTier()).isEqualTo("TIER0");
        assertThat(lockedPrincipal.getAuthorities()).hasSize(1);
        assertThat(lockedPrincipal.getStatus()).isEqualTo(org.oenexa.common.constant.AccountStatus.LOCKED);

        user.setAccountStatus("SUSPENDED");
        assertThat(sessionMfaService.buildUserPrincipal(user, true).getStatus())
                .isEqualTo(org.oenexa.common.constant.AccountStatus.SUSPENDED);

        user.setAccountStatus("CLOSED");
        assertThat(sessionMfaService.buildUserPrincipal(user, true).getStatus())
                .isEqualTo(org.oenexa.common.constant.AccountStatus.CLOSED);
    }
}
