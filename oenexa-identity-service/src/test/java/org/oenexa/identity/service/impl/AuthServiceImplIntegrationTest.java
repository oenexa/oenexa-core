package org.oenexa.identity.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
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

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AuthServiceImpl BDD Unit & Domain Integration Test Suite")
public class AuthServiceImplIntegrationTest {

    @Autowired
    private AuthService authService;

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
    @DisplayName("Given valid new user without phone, When register is called, Then user is saved with OTP and returns registration response")
    void shouldRegisterNewUserSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Alice", "Smith", "alice@example.com", "Password123!");

        // When
        RegisterResponse response = authService.register(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.uuid()).isNotBlank();
        assertThat(userRepository.existsByEmail("alice@example.com")).isTrue();

        UserEntity user = userRepository.findByEmail("alice@example.com").orElseThrow();
        assertThat(user.getEmailOtp()).isNotBlank();
        assertThat(user.getEmailOtpExpiresAt()).isAfter(LocalDateTime.now());
        assertThat(user.getPhoneOtp()).isNull();
    }

    @Test
    @DisplayName("Given valid new user with phone, When register is called, Then user is saved with both email and phone OTPs")
    void shouldRegisterUserWithPhoneSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Brian", "May", "brian@example.com", "Password123!", "+1234567890");

        // When
        RegisterResponse response = authService.register(request);

        // Then
        assertThat(response).isNotNull();
        UserEntity user = userRepository.findByEmail("brian@example.com").orElseThrow();
        assertThat(user.getPhoneNumber()).isEqualTo("+1234567890");
        assertThat(user.getEmailOtp()).isNotBlank();
        assertThat(user.getPhoneOtp()).isNotBlank();
        assertThat(user.getPhoneOtpExpiresAt()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("Given registration request with blank phone and null first/last names, When register is called, Then handles gracefully")
    void shouldRegisterUserWithBlankPhoneAndNullNames() {
        RegisterRequest request = new RegisterRequest(null, null, "nonames@example.com", "Password123!", "   ");
        RegisterResponse response = authService.register(request);

        assertThat(response).isNotNull();
        UserEntity user = userRepository.findByEmail("nonames@example.com").orElseThrow();
        assertThat(user.getFirstName()).isEmpty();
        assertThat(user.getLastName()).isEmpty();
        assertThat(user.getPhoneNumber()).isNull();
    }

    @Test
    @DisplayName("Given invalid email format or null, When register is called, Then BusinessException is thrown")
    void shouldFailRegisterWhenEmailFormatInvalid() {
        assertThrows(BusinessException.class, () ->
                authService.register(new RegisterRequest("Bad", "Email", "not-a-valid-email", "Password123!")));
        assertThrows(BusinessException.class, () ->
                authService.register(new RegisterRequest("Bad", "Email", null, "Password123!")));
    }

    @Test
    @DisplayName("Given weak password, When register is called, Then BusinessException is thrown")
    void shouldFailRegisterWhenPasswordWeak() {
        RegisterRequest request = new RegisterRequest("Weak", "Password", "weak@example.com", "password");
        assertThrows(BusinessException.class, () -> authService.register(request));
    }

    @Test
    @DisplayName("Given invalid phone number format, When register is called, Then BusinessException is thrown")
    void shouldFailRegisterWhenPhoneFormatInvalid() {
        RegisterRequest request = new RegisterRequest("Bad", "Phone", "badphone@example.com", "Password123!", "invalid-phone");
        assertThrows(BusinessException.class, () -> authService.register(request));
    }

    @Test
    @DisplayName("Given duplicate phone number, When register is called, Then DuplicateResourceException is thrown")
    void shouldFailRegisterWhenPhoneAlreadyExists() {
        RegisterRequest req1 = new RegisterRequest("User1", "One", "user1@example.com", "Password123!", "+1999888777");
        authService.register(req1);

        RegisterRequest req2 = new RegisterRequest("User2", "Two", "user2@example.com", "Password123!", "+1999888777");
        assertThrows(DuplicateResourceException.class, () -> authService.register(req2));
    }

    @Test
    @DisplayName("Given existing email, When register is called again, Then DuplicateResourceException is thrown")
    void shouldFailRegisterWhenEmailAlreadyExists() {
        // Given
        RegisterRequest request = new RegisterRequest("Alice", "Smith", "alice@example.com", "Password123!");
        authService.register(request);

        // When & Then
        assertThrows(DuplicateResourceException.class, () -> authService.register(request));
    }

    @Test
    @DisplayName("Given registered user, When login with correct credentials, Then JWT tokens and session are created")
    void shouldLoginSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Bob", "Jones", "bob@example.com", "Password123!");
        authService.register(request);

        // When
        LoginRequest loginReq = new LoginRequest("bob@example.com", "Password123!", null, "test-device", "192.168.1.100");
        LoginResponse response = authService.login(loginReq);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.mfaRequired()).isFalse();

        UserEntity user = userRepository.findByEmail("bob@example.com").orElseThrow();
        assertThat(user.getLastLoginIp()).isEqualTo("192.168.1.100");
        assertThat(user.getFailedLoginCount()).isEqualTo(0);

        assertThat(loginAuditRepository.findByUserIdOrderByCreatedAtDesc(user.getId())).isNotEmpty();
        assertThat(userSessionRepository.findBySessionToken(response.refreshToken())).isPresent();
    }

    @Test
    @DisplayName("Given non-existent user, When login is attempted, Then BusinessException is thrown")
    void shouldFailLoginWhenUserNotFound() {
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("nonexistent@example.com", "Password123!")));
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest(null, "Password123!")));
    }

    @Test
    @DisplayName("Given registered user, When login with incorrect password, Then failedLoginCount increments and BusinessException is thrown")
    void shouldFailLoginWhenPasswordIncorrect() {
        // Given
        RegisterRequest request = new RegisterRequest("Carol", "White", "carol@example.com", "Password123!");
        authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("carol@example.com", "WrongPassword!")));

        UserEntity user = userRepository.findByEmail("carol@example.com").orElseThrow();
        assertThat(user.getFailedLoginCount()).isEqualTo(1);

        // Test branch when failedLoginCount is null
        user.setFailedLoginCount(null);
        userRepository.save(user);
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("carol@example.com", "WrongPasswordAgain!")));
        UserEntity afterNull = userRepository.findByEmail("carol@example.com").orElseThrow();
        assertThat(afterNull.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Given 5 consecutive failed logins, When 5th attempt occurs, Then account is locked and subsequent logins rejected")
    void shouldLockAccountAfterFiveConsecutiveFailedAttempts() {
        // Given
        RegisterRequest request = new RegisterRequest("Lock", "Target", "lock@example.com", "Password123!");
        authService.register(request);

        // When: 5 consecutive failed attempts
        for (int i = 0; i < 5; i++) {
            assertThrows(BusinessException.class, () ->
                    authService.login(new LoginRequest("lock@example.com", "WrongPassword!")));
        }

        // Then: User is locked
        UserEntity lockedUser = userRepository.findByEmail("lock@example.com").orElseThrow();
        assertThat(lockedUser.getLockedUntil()).isNotNull();
        assertThat(lockedUser.getLockedUntil()).isAfter(LocalDateTime.now());

        // Subsequent login attempt while locked must be rejected
        BusinessException ex = assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("lock@example.com", "Password123!")));
        assertThat(ex.getMessage()).contains("temporarily locked");
    }

    @Test
    @DisplayName("Given locked user whose lockout expired, When login with valid credentials, Then lock is reset and login succeeds")
    void shouldAllowLoginAfterLockoutExpires() {
        // Given
        RegisterRequest request = new RegisterRequest("ExpiredLock", "User", "expiredlock@example.com", "Password123!");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("expiredlock@example.com").orElseThrow();
        user.setFailedLoginCount(5);
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1)); // Lock expired in past
        userRepository.save(user);

        // When
        LoginResponse response = authService.login(new LoginRequest("expiredlock@example.com", "Password123!"));

        // Then
        assertThat(response.accessToken()).isNotBlank();
        UserEntity updated = userRepository.findByEmail("expiredlock@example.com").orElseThrow();
        assertThat(updated.getFailedLoginCount()).isEqualTo(0);
        assertThat(updated.getLockedUntil()).isNull();
    }

    @Test
    @DisplayName("Given suspended user, When login is attempted, Then BusinessException is thrown")
    void shouldFailLoginWhenAccountNotActive() {
        // Given
        RegisterRequest request = new RegisterRequest("Dave", "Brown", "dave@example.com", "Password123!");
        authService.register(request);
        UserEntity user = userRepository.findByEmail("dave@example.com").orElseThrow();
        user.setAccountStatus("SUSPENDED");
        userRepository.save(user);

        // When & Then
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("dave@example.com", "Password123!")));
    }

    @Test
    @DisplayName("Given user with MFA enabled, When login without MFA code or with blank code, Then returns MFA_REQUIRED challenge response")
    void shouldRequireMfaChallengeWhenMfaEnabledAndNoCodeProvided() {
        // Given
        RegisterRequest request = new RegisterRequest("MfaUser", "One", "mfa1@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);
        authService.enableMfa(reg.uuid());
        String mfa1Secret = userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaSecret();
        authService.verifyMfa(reg.uuid(), mfa1Secret);

        // When: login without MFA code (null)
        LoginResponse response = authService.login(new LoginRequest("mfa1@example.com", "Password123!"));
        assertThat(response.mfaRequired()).isTrue();
        assertThat(response.mfaToken()).startsWith("mfa-challenge-");
        assertThat(response.accessToken()).isNull();

        // When: login with blank MFA code ("   ")
        LoginResponse blankResponse = authService.login(new LoginRequest("mfa1@example.com", "Password123!", "   ", null, null));
        assertThat(blankResponse.mfaRequired()).isTrue();
    }

    @Test
    @DisplayName("Given user with MFA enabled, When login with invalid MFA code, Then BusinessException is thrown")
    void shouldFailLoginWhenMfaCodeInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("MfaUser", "Two", "mfa2@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);
        authService.enableMfa(reg.uuid());
        String mfa2Secret = userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaSecret();
        authService.verifyMfa(reg.uuid(), mfa2Secret);

        // When & Then: invalid code and legacy hardcoded "123456" bypass must fail
        LoginRequest loginReq = new LoginRequest("mfa2@example.com", "Password123!", "999999", null, null);
        assertThrows(BusinessException.class, () -> authService.login(loginReq));
        LoginRequest bypassReq = new LoginRequest("mfa2@example.com", "Password123!", "123456", null, null);
        assertThrows(BusinessException.class, () -> authService.login(bypassReq));
    }

    @Test
    @DisplayName("Given user with MFA enabled, When login with valid MFA code, Then login succeeds with JWT tokens")
    void shouldLoginSuccessfullyWithValidMfaCode() {
        // Given
        RegisterRequest request = new RegisterRequest("MfaUser", "Three", "mfa3@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);
        authService.enableMfa(reg.uuid());
        String mfa3Secret = userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaSecret();
        authService.verifyMfa(reg.uuid(), mfa3Secret);

        // When
        LoginRequest loginReq = new LoginRequest("mfa3@example.com", "Password123!", mfa3Secret, "device-x", "127.0.0.1");
        LoginResponse response = authService.login(loginReq);

        // Then
        assertThat(response.mfaRequired()).isFalse();
        assertThat(response.accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("Given unverified user, When verifyEmail with valid OTP, Then emailVerified is true and OTP cleared")
    void shouldVerifyEmailSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Eve", "Taylor", "eve@example.com", "Password123!");
        authService.register(request);

        UserEntity before = userRepository.findByEmail("eve@example.com").orElseThrow();
        String generatedOtp = before.getEmailOtp();

        // When: verify with generated OTP
        authService.verifyEmail("eve@example.com", generatedOtp);

        // Then
        UserEntity user = userRepository.findByEmail("eve@example.com").orElseThrow();
        assertThat(user.getEmailVerified()).isTrue();
        assertThat(user.getEmailOtp()).isNull();
        assertThat(user.getEmailOtpExpiresAt()).isNull();
    }

    @Test
    @DisplayName("Given pending user, When verifyEmail is completed, Then accountStatus transitions to ACTIVE")
    void shouldActivatePendingAccountOnEmailVerification() {
        // Given
        RegisterRequest request = new RegisterRequest("PendingUser", "P", "pending@example.com", "Password123!");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("pending@example.com").orElseThrow();
        String generatedOtp = user.getEmailOtp();
        user.setAccountStatus("PENDING");
        userRepository.save(user);

        // When
        authService.verifyEmail("pending@example.com", generatedOtp);

        // Then
        UserEntity activated = userRepository.findByEmail("pending@example.com").orElseThrow();
        assertThat(activated.getAccountStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Given email verification, When user not found or email null, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenUserNotFoundOrNull() {
        assertThrows(BusinessException.class, () -> authService.verifyEmail("unknown@example.com", "123456"));
        assertThrows(BusinessException.class, () -> authService.verifyEmail(null, "123456"));
    }

    @Test
    @DisplayName("Given already verified user, When verifyEmail is called again, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenAlreadyVerified() {
        // Given
        RegisterRequest request = new RegisterRequest("Frank", "Miller", "frank@example.com", "Password123!");
        authService.register(request);
        String generatedOtp = userRepository.findByEmail("frank@example.com").orElseThrow().getEmailOtp();
        authService.verifyEmail("frank@example.com", generatedOtp);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("frank@example.com", generatedOtp));
    }

    @Test
    @DisplayName("Given expired email OTP, When verifyEmail is attempted, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenOtpExpired() {
        // Given
        RegisterRequest request = new RegisterRequest("ExpiredEmail", "Test", "expiredemail@example.com", "Password123!");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("expiredemail@example.com").orElseThrow();
        String generatedOtp = user.getEmailOtp();
        user.setEmailOtpExpiresAt(LocalDateTime.now().minusMinutes(5));
        userRepository.save(user);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("expiredemail@example.com", generatedOtp));
    }

    @Test
    @DisplayName("Given null emailOtpExpiresAt, When verifyEmail is called, Then verifies successfully without expiry check")
    void shouldVerifyEmailWhenExpiryIsNull() {
        RegisterRequest request = new RegisterRequest("NullEmailExpiry", "User", "nullemailexp@example.com", "Password123!");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("nullemailexp@example.com").orElseThrow();
        String generatedOtp = user.getEmailOtp();
        user.setEmailOtpExpiresAt(null);
        userRepository.save(user);

        authService.verifyEmail("nullemailexp@example.com", generatedOtp);
        UserEntity updated = userRepository.findByEmail("nullemailexp@example.com").orElseThrow();
        assertThat(updated.getEmailVerified()).isTrue();
    }

    @Test
    @DisplayName("Given unverified user, When verifyEmail with wrong OTP, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenOtpInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Grace", "Hall", "grace@example.com", "Password123!");
        authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", "999999"));
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", null));
    }

    @Test
    @DisplayName("Given user with phone, When verifyPhone with valid generated OTP, Then phoneVerified is true")
    void shouldVerifyPhoneSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Hank", "Green", "hank@example.com", "Password123!", "+1234567890");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("hank@example.com").orElseThrow();
        String generatedPhoneOtp = user.getPhoneOtp();

        // When
        authService.verifyPhone("+1234567890", generatedPhoneOtp);

        // Then
        UserEntity updated = userRepository.findByPhoneNumber("+1234567890").orElseThrow();
        assertThat(updated.getPhoneVerified()).isTrue();
        assertThat(updated.getPhoneOtp()).isNull();
    }

    @Test
    @DisplayName("Given expired phone OTP, When verifyPhone is called, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenOtpExpired() {
        // Given
        RegisterRequest request = new RegisterRequest("ExpiredPhone", "P", "expiredphone@example.com", "Password123!", "+1444333222");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("expiredphone@example.com").orElseThrow();
        String generatedPhoneOtp = user.getPhoneOtp();
        user.setPhoneOtpExpiresAt(LocalDateTime.now().minusMinutes(10));
        userRepository.save(user);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1444333222", generatedPhoneOtp));
    }

    @Test
    @DisplayName("Given null phoneOtpExpiresAt, When verifyPhone is called, Then verifies successfully without expiry check")
    void shouldVerifyPhoneWhenExpiryIsNull() {
        RegisterRequest request = new RegisterRequest("NullPhoneExp", "User", "nullphoneexp@example.com", "Password123!", "+1555666777");
        authService.register(request);

        UserEntity user = userRepository.findByEmail("nullphoneexp@example.com").orElseThrow();
        String generatedPhoneOtp = user.getPhoneOtp();
        user.setPhoneOtpExpiresAt(null);
        userRepository.save(user);

        authService.verifyPhone("+1555666777", generatedPhoneOtp);
        UserEntity updated = userRepository.findByPhoneNumber("+1555666777").orElseThrow();
        assertThat(updated.getPhoneVerified()).isTrue();
    }

    @Test
    @DisplayName("Given phone verification, When phone not found or null, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenUserNotFoundOrNull() {
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+9999999999", "123456"));
        assertThrows(BusinessException.class, () -> authService.verifyPhone(null, "123456"));
    }

    @Test
    @DisplayName("Given already verified phone, When verifyPhone is called again, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenAlreadyVerified() {
        // Given
        RegisterRequest request = new RegisterRequest("Ian", "Clark", "ian@example.com", "Password123!", "+1987654321");
        authService.register(request);
        String generatedPhoneOtp = userRepository.findByPhoneNumber("+1987654321").orElseThrow().getPhoneOtp();
        authService.verifyPhone("+1987654321", generatedPhoneOtp);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1987654321", generatedPhoneOtp));
    }

    @Test
    @DisplayName("Given user with phone, When verifyPhone with wrong OTP or null, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenOtpInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Jack", "Ross", "jack@example.com", "Password123!", "+1555444333");
        authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1555444333", "000000"));
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1555444333", null));
    }

    @Test
    @DisplayName("Given user, When enableMfa and verifyMfa called, Then mfaEnabled is true")
    void shouldEnableAndVerifyMfaSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Karen", "King", "karen@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);

        // When
        authService.enableMfa(reg.uuid());
        String mfaSecret = userRepository.findByUuid(reg.uuid()).orElseThrow().getMfaSecret();
        authService.verifyMfa(reg.uuid(), mfaSecret);

        // Then
        UserEntity user = userRepository.findByUuid(reg.uuid()).orElseThrow();
        assertThat(user.getMfaEnabled()).isTrue();
        assertThat(user.getMfaSecret()).isNotBlank();
    }

    @Test
    @DisplayName("Given user without MFA initiated, When verifyMfa called, Then BusinessException is thrown")
    void shouldFailVerifyMfaWhenSecretNotInitiated() {
        // Given
        RegisterRequest request = new RegisterRequest("Leo", "Scott", "leo@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), "123456"));
    }

    @Test
    @DisplayName("Given user with MFA initiated, When verifyMfa called with invalid code or null, Then BusinessException is thrown")
    void shouldFailVerifyMfaWhenCodeInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Mia", "Adams", "mia@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);
        authService.enableMfa(reg.uuid());

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), "999999"));
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), null));
    }

    @Test
    @DisplayName("Given valid refresh token, When refreshToken is called, Then new access token is returned")
    void shouldRefreshTokenSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Noah", "Baker", "noah@example.com", "Password123!");
        authService.register(request);
        LoginResponse loginRes = authService.login(new LoginRequest("noah@example.com", "Password123!"));

        // When
        LoginResponse refreshRes = authService.refreshToken(loginRes.refreshToken());

        // Then
        assertThat(refreshRes).isNotNull();
        assertThat(refreshRes.accessToken()).isNotBlank();
        assertThat(refreshRes.refreshToken()).isEqualTo(loginRes.refreshToken());
    }

    @Test
    @DisplayName("Given invalid refresh token string, When refreshToken is called, Then BusinessException is thrown")
    void shouldFailRefreshTokenWhenInvalid() {
        assertThrows(BusinessException.class, () -> authService.refreshToken("invalid.jwt.token"));
    }

    @Test
    @DisplayName("Given inactive user with valid refresh token, When refreshToken is called, Then BusinessException is thrown")
    void shouldFailRefreshTokenWhenUserInactive() {
        // Given
        RegisterRequest request = new RegisterRequest("Olivia", "Nelson", "olivia@example.com", "Password123!");
        authService.register(request);
        LoginResponse loginRes = authService.login(new LoginRequest("olivia@example.com", "Password123!"));

        UserEntity user = userRepository.findByEmail("olivia@example.com").orElseThrow();
        user.setAccountStatus("LOCKED");
        userRepository.save(user);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.refreshToken(loginRes.refreshToken()));
    }

    @Test
    @DisplayName("Given active user session, When logout is invoked with bearer token, Then session is deactivated")
    void shouldLogoutSuccessfullyAndDeactivateSession() {
        // Given: registered and logged in user
        RegisterRequest request = new RegisterRequest("SessionUser", "S", "session@example.com", "Password123!");
        authService.register(request);
        LoginResponse loginRes = authService.login(new LoginRequest("session@example.com", "Password123!"));

        Optional<UserSessionEntity> sessionBefore = userSessionRepository.findBySessionToken(loginRes.refreshToken());
        assertThat(sessionBefore).isPresent();
        assertThat(sessionBefore.get().getIsActive()).isTrue();

        // When: logout with Bearer prefix
        authService.logout("Bearer " + loginRes.refreshToken());

        // Then: session isActive is false
        Optional<UserSessionEntity> sessionAfter = userSessionRepository.findBySessionToken(loginRes.refreshToken());
        assertThat(sessionAfter).isPresent();
        assertThat(sessionAfter.get().getIsActive()).isFalse();

        // And: logout without bearer, or null
        authService.logout("raw-token-without-bearer");
        authService.logout(null);
    }

    @Test
    @DisplayName("Given non-existent user, When enableMfa is called, Then BusinessException is thrown")
    void shouldFailEnableMfaWhenUserNotFound() {
        assertThrows(BusinessException.class, () -> authService.enableMfa("nonexistent-uuid-1234"));
    }

    @Test
    @DisplayName("Given non-existent user, When verifyMfa is called, Then BusinessException is thrown")
    void shouldFailVerifyMfaWhenUserNotFound() {
        assertThrows(BusinessException.class, () -> authService.verifyMfa("nonexistent-uuid-1234", "123456"));
    }

    @Test
    @DisplayName("Given deleted user with valid refresh token, When refreshToken is called, Then BusinessException is thrown")
    void shouldFailRefreshTokenWhenUserNotFound() {
        // Given
        RegisterRequest request = new RegisterRequest("Peter", "Pan", "peter@example.com", "Password123!");
        authService.register(request);
        LoginResponse loginRes = authService.login(new LoginRequest("peter@example.com", "Password123!"));

        // Delete user from repository
        UserEntity user = userRepository.findByEmail("peter@example.com").orElseThrow();
        userRepository.delete(user);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.refreshToken(loginRes.refreshToken()));
    }
}
