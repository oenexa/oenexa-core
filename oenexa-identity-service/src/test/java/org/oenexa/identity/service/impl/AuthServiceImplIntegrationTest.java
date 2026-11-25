package org.oenexa.identity.service.impl;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.identity.dto.request.RegisterRequest;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.repository.LoginAuditRepository;
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.repository.UserSessionRepository;
import org.oenexa.identity.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AuthServiceImpl Registration & OTP Verification Integration Test Suite")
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
    @DisplayName("Given valid new user without phone, When register is called, Then user is saved with email OTP")
    void shouldRegisterNewUserSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Alice", "Smith", "alice@example.com", "Password123!");

        // When
        RegisterResponse response = authService.register(request);

        // Then
        assertThat(response.uuid()).isNotBlank();
        UserEntity user = userRepository.findByEmail("alice@example.com").orElseThrow();
        assertThat(user.getEmailOtp()).isNotBlank();
        assertThat(user.getEmailOtpExpiresAt()).isAfter(LocalDateTime.now());
        assertThat(user.getPhoneOtp()).isNull();
    }

    @Test
    @DisplayName("Given valid new user with phone or blank fields, When register is called, Then handles phone/nulls cleanly")
    void shouldRegisterUserWithPhoneAndHandleBlankFields() {
        // Given & When
        authService.register(new RegisterRequest("Brian", "May", "brian@example.com", "Password123!", "+1234567890"));
        authService.register(new RegisterRequest(null, null, "nonames@example.com", "Password123!", "   "));

        // Then
        UserEntity brian = userRepository.findByEmail("brian@example.com").orElseThrow();
        assertThat(brian.getPhoneNumber()).isEqualTo("+1234567890");
        assertThat(brian.getPhoneOtp()).isNotBlank();
        UserEntity noNames = userRepository.findByEmail("nonames@example.com").orElseThrow();
        assertThat(noNames.getFirstName()).isEmpty();
        assertThat(noNames.getPhoneNumber()).isNull();
    }

    @Test
    @DisplayName("Given invalid inputs or duplicate contacts, When register is called, Then reject cleanly")
    void shouldRejectInvalidOrDuplicateRegistrations() {
        assertThrows(BusinessException.class, () -> authService.register(new RegisterRequest("B", "E", "not-email", "Password123!")));
        assertThrows(BusinessException.class, () -> authService.register(new RegisterRequest("B", "E", null, "Password123!")));
        assertThrows(BusinessException.class, () -> authService.register(new RegisterRequest("W", "P", "weak@example.com", "password")));
        assertThrows(BusinessException.class, () -> authService.register(new RegisterRequest("B", "P", "badp@example.com", "Password123!", "invalid")));

        authService.register(new RegisterRequest("User1", "One", "user1@example.com", "Password123!", "+1999888777"));
        assertThrows(DuplicateResourceException.class, () ->
                authService.register(new RegisterRequest("User2", "Two", "user2@example.com", "Password123!", "+1999888777")));
        assertThrows(DuplicateResourceException.class, () ->
                authService.register(new RegisterRequest("User1", "Dup", "user1@example.com", "Password123!")));
    }

    @Test
    @DisplayName("Given unverified user, When verifyEmail succeeds or PENDING user verifies, Then activate email")
    void shouldVerifyEmailAndActivatePendingUser() {
        // Given
        authService.register(new RegisterRequest("Eve", "Taylor", "eve@example.com", "Password123!"));
        String otp = userRepository.findByEmail("eve@example.com").orElseThrow().getEmailOtp();

        // When
        authService.verifyEmail("eve@example.com", otp);

        // Then
        UserEntity eve = userRepository.findByEmail("eve@example.com").orElseThrow();
        assertThat(eve.getEmailVerified()).isTrue();
        assertThat(eve.getEmailOtp()).isNull();

        // Pending activation & null expiry
        authService.register(new RegisterRequest("Pend", "User", "pend@example.com", "Password123!"));
        UserEntity pend = userRepository.findByEmail("pend@example.com").orElseThrow();
        pend.setAccountStatus("PENDING");
        pend.setEmailOtpExpiresAt(null);
        userRepository.save(pend);
        authService.verifyEmail("pend@example.com", pend.getEmailOtp());
        assertThat(userRepository.findByEmail("pend@example.com").orElseThrow().getAccountStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Given invalid, expired, duplicate, or missing email OTP cases, When verifyEmail called, Then throw BusinessException")
    void shouldRejectInvalidEmailVerificationCases() {
        assertThrows(BusinessException.class, () -> authService.verifyEmail("unknown@example.com", "123456"));
        assertThrows(BusinessException.class, () -> authService.verifyEmail(null, "123456"));

        authService.register(new RegisterRequest("Grace", "Hall", "grace@example.com", "Password123!"));
        String otp = userRepository.findByEmail("grace@example.com").orElseThrow().getEmailOtp();
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", "999999"));
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", null));
        authService.verifyEmail("grace@example.com", otp);
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", otp));

        authService.register(new RegisterRequest("Exp", "User", "expemail@example.com", "Password123!"));
        UserEntity exp = userRepository.findByEmail("expemail@example.com").orElseThrow();
        exp.setEmailOtpExpiresAt(LocalDateTime.now().minusMinutes(5));
        userRepository.save(exp);
        assertThrows(BusinessException.class, () -> authService.verifyEmail("expemail@example.com", exp.getEmailOtp()));
    }

    @Test
    @DisplayName("Given user with phone, When verifyPhone handles valid, null-expiry, expired, and invalid cases, Then enforce OTP rules")
    void shouldHandlePhoneVerificationScenarios() {
        // Valid phone verification
        authService.register(new RegisterRequest("Hank", "Green", "hank@example.com", "Password123!", "+1234567890"));
        String hankOtp = userRepository.findByEmail("hank@example.com").orElseThrow().getPhoneOtp();
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1234567890", "000000"));
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1234567890", null));
        authService.verifyPhone("+1234567890", hankOtp);
        assertThat(userRepository.findByPhoneNumber("+1234567890").orElseThrow().getPhoneVerified()).isTrue();
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1234567890", hankOtp));

        // Null expiry verifies
        authService.register(new RegisterRequest("NullExp", "P", "nullph@example.com", "Password123!", "+1555666777"));
        UserEntity nullExp = userRepository.findByPhoneNumber("+1555666777").orElseThrow();
        nullExp.setPhoneOtpExpiresAt(null);
        userRepository.save(nullExp);
        authService.verifyPhone("+1555666777", nullExp.getPhoneOtp());
        assertThat(userRepository.findByPhoneNumber("+1555666777").orElseThrow().getPhoneVerified()).isTrue();

        // Expired & unknown
        authService.register(new RegisterRequest("ExpPh", "P", "expph@example.com", "Password123!", "+1444333222"));
        UserEntity expPh = userRepository.findByPhoneNumber("+1444333222").orElseThrow();
        expPh.setPhoneOtpExpiresAt(LocalDateTime.now().minusMinutes(10));
        userRepository.save(expPh);
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1444333222", expPh.getPhoneOtp()));
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+9999999999", "123456"));
        assertThrows(BusinessException.class, () -> authService.verifyPhone(null, "123456"));
    }
}
