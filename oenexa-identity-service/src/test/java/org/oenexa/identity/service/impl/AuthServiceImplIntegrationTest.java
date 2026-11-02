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
import org.oenexa.identity.repository.UserRepository;
import org.oenexa.identity.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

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

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Given valid new user, When register is called, Then user is saved and returns registration response")
    void shouldRegisterNewUserSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Alice", "Smith", "alice@example.com", "Password123!");

        // When
        RegisterResponse response = authService.register(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.uuid()).isNotBlank();
        assertThat(userRepository.existsByEmail("alice@example.com")).isTrue();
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
    @DisplayName("Given registered user, When login with correct credentials, Then JWT tokens returned")
    void shouldLoginSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Bob", "Jones", "bob@example.com", "Password123!");
        authService.register(request);

        // When
        LoginResponse response = authService.login(new LoginRequest("bob@example.com", "Password123!"));

        // Then
        assertThat(response).isNotNull();
        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
    }

    @Test
    @DisplayName("Given non-existent user, When login is attempted, Then BusinessException is thrown")
    void shouldFailLoginWhenUserNotFound() {
        // Given & When & Then
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("nonexistent@example.com", "Password123!")));
    }

    @Test
    @DisplayName("Given registered user, When login with incorrect password, Then BusinessException is thrown")
    void shouldFailLoginWhenPasswordIncorrect() {
        // Given
        RegisterRequest request = new RegisterRequest("Carol", "White", "carol@example.com", "Password123!");
        authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () ->
                authService.login(new LoginRequest("carol@example.com", "WrongPassword!")));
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
    @DisplayName("Given unverified user, When verifyEmail with valid OTP, Then emailVerified is true")
    void shouldVerifyEmailSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Eve", "Taylor", "eve@example.com", "Password123!");
        authService.register(request);

        // When
        authService.verifyEmail("eve@example.com", "123456");

        // Then
        UserEntity user = userRepository.findByEmail("eve@example.com").orElseThrow();
        assertThat(user.getEmailVerified()).isTrue();
    }

    @Test
    @DisplayName("Given email verification, When user not found, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenUserNotFound() {
        // Given & When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("unknown@example.com", "123456"));
    }

    @Test
    @DisplayName("Given already verified user, When verifyEmail is called again, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenAlreadyVerified() {
        // Given
        RegisterRequest request = new RegisterRequest("Frank", "Miller", "frank@example.com", "Password123!");
        authService.register(request);
        authService.verifyEmail("frank@example.com", "123456");

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("frank@example.com", "123456"));
    }

    @Test
    @DisplayName("Given unverified user, When verifyEmail with wrong OTP, Then BusinessException is thrown")
    void shouldFailVerifyEmailWhenOtpInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Grace", "Hall", "grace@example.com", "Password123!");
        authService.register(request);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyEmail("grace@example.com", "999999"));
    }

    @Test
    @DisplayName("Given user with phone, When verifyPhone with valid OTP, Then phoneVerified is true")
    void shouldVerifyPhoneSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Hank", "Green", "hank@example.com", "Password123!");
        authService.register(request);
        UserEntity user = userRepository.findByEmail("hank@example.com").orElseThrow();
        user.setPhoneNumber("+1234567890");
        userRepository.save(user);

        // When
        authService.verifyPhone("+1234567890", "123456");

        // Then
        UserEntity updated = userRepository.findByPhoneNumber("+1234567890").orElseThrow();
        assertThat(updated.getPhoneVerified()).isTrue();
    }

    @Test
    @DisplayName("Given phone verification, When phone not found, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenUserNotFound() {
        // Given & When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+9999999999", "123456"));
    }

    @Test
    @DisplayName("Given already verified phone, When verifyPhone is called again, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenAlreadyVerified() {
        // Given
        RegisterRequest request = new RegisterRequest("Ian", "Clark", "ian@example.com", "Password123!");
        authService.register(request);
        UserEntity user = userRepository.findByEmail("ian@example.com").orElseThrow();
        user.setPhoneNumber("+1987654321");
        userRepository.save(user);
        authService.verifyPhone("+1987654321", "123456");

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1987654321", "123456"));
    }

    @Test
    @DisplayName("Given user with phone, When verifyPhone with wrong OTP, Then BusinessException is thrown")
    void shouldFailVerifyPhoneWhenOtpInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Jack", "Ross", "jack@example.com", "Password123!");
        authService.register(request);
        UserEntity user = userRepository.findByEmail("jack@example.com").orElseThrow();
        user.setPhoneNumber("+1555444333");
        userRepository.save(user);

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyPhone("+1555444333", "000000"));
    }

    @Test
    @DisplayName("Given user, When enableMfa and verifyMfa called, Then mfaEnabled is true")
    void shouldEnableAndVerifyMfaSuccessfully() {
        // Given
        RegisterRequest request = new RegisterRequest("Karen", "King", "karen@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);

        // When
        authService.enableMfa(reg.uuid());
        authService.verifyMfa(reg.uuid(), "123456");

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
    @DisplayName("Given user with MFA initiated, When verifyMfa called with invalid code, Then BusinessException is thrown")
    void shouldFailVerifyMfaWhenCodeInvalid() {
        // Given
        RegisterRequest request = new RegisterRequest("Mia", "Adams", "mia@example.com", "Password123!");
        RegisterResponse reg = authService.register(request);
        authService.enableMfa(reg.uuid());

        // When & Then
        assertThrows(BusinessException.class, () -> authService.verifyMfa(reg.uuid(), "999999"));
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
        // Given & When & Then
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
    @DisplayName("Given user session, When logout is invoked, Then executes gracefully")
    void shouldLogoutSuccessfully() {
        // Given & When & Then
        authService.logout("Bearer test-token-123");
        authService.logout("raw-token-without-bearer");
        authService.logout(null);
    }

    @Test
    @DisplayName("Given non-existent user, When enableMfa is called, Then BusinessException is thrown")
    void shouldFailEnableMfaWhenUserNotFound() {
        // Given & When & Then
        assertThrows(BusinessException.class, () -> authService.enableMfa("nonexistent-uuid-1234"));
    }

    @Test
    @DisplayName("Given non-existent user, When verifyMfa is called, Then BusinessException is thrown")
    void shouldFailVerifyMfaWhenUserNotFound() {
        // Given & When & Then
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
