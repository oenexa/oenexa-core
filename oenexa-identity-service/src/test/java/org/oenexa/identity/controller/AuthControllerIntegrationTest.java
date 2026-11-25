package org.oenexa.identity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.identity.dto.request.*;
import org.oenexa.identity.dto.response.LoginResponse;
import org.oenexa.identity.dto.response.RegisterResponse;
import org.oenexa.identity.entity.UserEntity;
import org.oenexa.identity.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("AuthController BDD Integration Test Suite")
public class AuthControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    private ObjectMapper objectMapper = new ObjectMapper();

    private HttpClient httpClient;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        httpClient = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Given new user details, When POST /api/v1/auth/register and /api/v1/auth/login are executed, Then returns 201 Created and 200 OK with valid JWT")
    void shouldRegisterAndLoginSuccessfully() throws Exception {
        // Given: valid user registration details
        RegisterRequest registerRequest = new RegisterRequest(
                "John", "Doe", "john.doe@example.com", "Password123!"
        );

        HttpRequest reqRegister = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();

        // When: register endpoint is called
        HttpResponse<String> resRegister = httpClient.send(reqRegister, HttpResponse.BodyHandlers.ofString());

        // Then: user created with HTTP 201 and non-blank UUID
        assertThat(resRegister.statusCode()).isEqualTo(201);
        RegisterResponse regResponse = objectMapper.readValue(resRegister.body(), RegisterResponse.class);
        assertThat(regResponse.uuid()).isNotBlank();

        // Given: registered credentials for login
        LoginRequest loginRequest = new LoginRequest("john.doe@example.com", "Password123!");
        HttpRequest reqLogin = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(loginRequest)))
                .build();

        // When: login endpoint is called
        HttpResponse<String> resLogin = httpClient.send(reqLogin, HttpResponse.BodyHandlers.ofString());

        // Then: HTTP 200 returned with valid access token
        assertThat(resLogin.statusCode()).isEqualTo(200);
        LoginResponse loginResponse = objectMapper.readValue(resLogin.body(), LoginResponse.class);
        assertThat(loginResponse.accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("Given user with phone and device metadata, When register and login via REST, Then succeeds with HTTP 201 and 200")
    void shouldRegisterWithPhoneAndLoginWithDeviceInfoViaRest() throws Exception {
        // Given
        RegisterRequest registerRequest = new RegisterRequest(
                "Phone", "User", "phone.rest@example.com", "Password123!", "+1234567890"
        );
        HttpRequest reqRegister = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();

        // When: register
        HttpResponse<String> resRegister = httpClient.send(reqRegister, HttpResponse.BodyHandlers.ofString());
        assertThat(resRegister.statusCode()).isEqualTo(201);

        // When: login with device and ip
        LoginRequest loginRequest = new LoginRequest("phone.rest@example.com", "Password123!", null, "macbook-pro", "10.0.0.1");
        HttpRequest reqLogin = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(loginRequest)))
                .build();

        HttpResponse<String> resLogin = httpClient.send(reqLogin, HttpResponse.BodyHandlers.ofString());
        assertThat(resLogin.statusCode()).isEqualTo(200);
        LoginResponse loginResponse = objectMapper.readValue(resLogin.body(), LoginResponse.class);
        assertThat(loginResponse.accessToken()).isNotBlank();
        assertThat(loginResponse.mfaRequired()).isFalse();
    }

    @Test
    @DisplayName("Given registered user, When POST /api/v1/auth/verify-email and /api/v1/auth/verify-phone, Then returns HTTP 200 OK")
    void shouldVerifyEmailAndPhoneViaRest() throws Exception {
        // Given
        RegisterRequest registerRequest = new RegisterRequest(
                "Paul", "Pogba", "paul@example.com", "Password123!"
        );
        HttpRequest reqRegister = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();
        httpClient.send(reqRegister, HttpResponse.BodyHandlers.ofString());

        UserEntity user = userRepository.findByEmail("paul@example.com").orElseThrow();
        String realEmailOtp = user.getEmailOtp();
        user.setPhoneNumber("+447700900077");
        String realPhoneOtp = user.getPhoneOtp() != null ? user.getPhoneOtp() : "654321";
        user.setPhoneOtp(realPhoneOtp);
        userRepository.save(user);

        // Hardcoded bypass "123456" must fail unless it matches generated OTP
        if (!"123456".equals(realEmailOtp)) {
            VerifyOtpRequest bogusEmailOtp = new VerifyOtpRequest("paul@example.com", null, "123456");
            HttpRequest reqBogusEmail = HttpRequest.newBuilder()
                    .uri(new URI("http://localhost:" + port + "/api/v1/auth/verify-email"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(bogusEmailOtp)))
                    .build();
            HttpResponse<String> resBogusEmail = httpClient.send(reqBogusEmail, HttpResponse.BodyHandlers.ofString());
            assertThat(resBogusEmail.statusCode()).isNotEqualTo(200);
        }

        // When: verify email
        VerifyOtpRequest emailOtp = new VerifyOtpRequest("paul@example.com", null, realEmailOtp);
        HttpRequest reqEmailVerify = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/verify-email"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(emailOtp)))
                .build();
        HttpResponse<String> resEmailVerify = httpClient.send(reqEmailVerify, HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(resEmailVerify.statusCode()).isEqualTo(200);

        // When: verify phone
        VerifyOtpRequest phoneOtp = new VerifyOtpRequest(null, "+447700900077", realPhoneOtp);
        HttpRequest reqPhoneVerify = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/verify-phone"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(phoneOtp)))
                .build();
        HttpResponse<String> resPhoneVerify = httpClient.send(reqPhoneVerify, HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(resPhoneVerify.statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given user, When POST /api/v1/auth/mfa/enable and /api/v1/auth/mfa/verify, Then returns HTTP 200 OK and enforces MFA challenge on login")
    void shouldEnableAndVerifyMfaViaRest() throws Exception {
        // Given
        RegisterRequest registerRequest = new RegisterRequest(
                "Lucas", "Modric", "lucas@example.com", "Password123!"
        );
        HttpRequest reqRegister = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();
        HttpResponse<String> regRes = httpClient.send(reqRegister, HttpResponse.BodyHandlers.ofString());
        RegisterResponse regData = objectMapper.readValue(regRes.body(), RegisterResponse.class);

        // When: enable MFA
        EnableMfaRequest enableReq = new EnableMfaRequest(regData.uuid());
        HttpRequest reqEnable = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/mfa/enable"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(enableReq)))
                .build();
        HttpResponse<String> resEnable = httpClient.send(reqEnable, HttpResponse.BodyHandlers.ofString());
        assertThat(resEnable.statusCode()).isEqualTo(200);

        String mfaSecret = userRepository.findByEmail("lucas@example.com").orElseThrow().getMfaSecret();
        assertThat(mfaSecret).isNotBlank();

        // Hardcoded "123456" must fail MFA verification
        VerifyMfaRequest bogusVerifyReq = new VerifyMfaRequest(regData.uuid(), "123456");
        HttpRequest reqBogusVerify = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/mfa/verify"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(bogusVerifyReq)))
                .build();
        HttpResponse<String> resBogusVerify = httpClient.send(reqBogusVerify, HttpResponse.BodyHandlers.ofString());
        assertThat(resBogusVerify.statusCode()).isNotEqualTo(200);

        // When: verify MFA with genuine RFC 6238 TOTP code
        String totpCode = org.oenexa.common.util.TotpUtils.generateTotp(
                mfaSecret, java.time.Instant.now().getEpochSecond());
        VerifyMfaRequest verifyReq = new VerifyMfaRequest(regData.uuid(), totpCode);
        HttpRequest reqVerify = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/mfa/verify"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(verifyReq)))
                .build();
        HttpResponse<String> resVerify = httpClient.send(reqVerify, HttpResponse.BodyHandlers.ofString());
        assertThat(resVerify.statusCode()).isEqualTo(200);

        // When: login without MFA code -> returns challenge
        LoginRequest reqWithoutMfa = new LoginRequest("lucas@example.com", "Password123!");
        HttpRequest reqLoginChallenge = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqWithoutMfa)))
                .build();
        HttpResponse<String> resChallenge = httpClient.send(reqLoginChallenge, HttpResponse.BodyHandlers.ofString());
        assertThat(resChallenge.statusCode()).isEqualTo(200);
        LoginResponse mfaChallengeRes = objectMapper.readValue(resChallenge.body(), LoginResponse.class);
        assertThat(mfaChallengeRes.mfaRequired()).isTrue();

        // When: login with MFA TOTP code -> succeeds
        String loginTotp = org.oenexa.common.util.TotpUtils.generateTotp(
                mfaSecret, java.time.Instant.now().getEpochSecond());
        LoginRequest reqWithMfa = new LoginRequest("lucas@example.com", "Password123!", loginTotp, null, null);
        HttpRequest reqLoginSuccess = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reqWithMfa)))
                .build();
        HttpResponse<String> resSuccess = httpClient.send(reqLoginSuccess, HttpResponse.BodyHandlers.ofString());
        assertThat(resSuccess.statusCode()).isEqualTo(200);
        LoginResponse finalLogin = objectMapper.readValue(resSuccess.body(), LoginResponse.class);
        assertThat(finalLogin.mfaRequired()).isFalse();
        assertThat(finalLogin.accessToken()).isNotBlank();
    }

    @Test
    @DisplayName("Given active token, When POST /api/v1/auth/refresh and /api/v1/auth/logout, Then returns HTTP 200 OK")
    void shouldRefreshAndLogoutViaRest() throws Exception {
        // Given
        RegisterRequest registerRequest = new RegisterRequest(
                "Toni", "Kroos", "toni@example.com", "Password123!"
        );
        HttpRequest reqRegister = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(registerRequest)))
                .build();
        httpClient.send(reqRegister, HttpResponse.BodyHandlers.ofString());

        LoginRequest loginRequest = new LoginRequest("toni@example.com", "Password123!");
        HttpRequest reqLogin = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(loginRequest)))
                .build();
        HttpResponse<String> resLogin = httpClient.send(reqLogin, HttpResponse.BodyHandlers.ofString());
        LoginResponse loginData = objectMapper.readValue(resLogin.body(), LoginResponse.class);

        // When: refresh token
        RefreshTokenRequest refreshReq = new RefreshTokenRequest(loginData.refreshToken());
        HttpRequest reqRefresh = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/refresh"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(refreshReq)))
                .build();
        HttpResponse<String> resRefresh = httpClient.send(reqRefresh, HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(resRefresh.statusCode()).isEqualTo(200);

        // When: logout
        HttpRequest reqLogout = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/api/v1/auth/logout"))
                .header("Authorization", "Bearer " + loginData.accessToken())
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resLogout = httpClient.send(reqLogout, HttpResponse.BodyHandlers.ofString());

        // Then
        assertThat(resLogout.statusCode()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given public OIDC discovery endpoints, When GET /.well-known/openid-configuration and /.well-known/jwks.json, Then HTTP 200 with metadata and keys")
    void shouldExposeOidcDiscoveryAndJwksWithoutAuthentication() throws Exception {
        HttpRequest reqOidc = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/.well-known/openid-configuration"))
                .GET()
                .build();
        HttpResponse<String> resOidc = httpClient.send(reqOidc, HttpResponse.BodyHandlers.ofString());
        assertThat(resOidc.statusCode()).isEqualTo(200);
        assertThat(resOidc.body()).contains("\"jwks_uri\"").contains("\"RS256\"");

        HttpRequest reqJwks = HttpRequest.newBuilder()
                .uri(new URI("http://localhost:" + port + "/.well-known/jwks.json"))
                .GET()
                .build();
        HttpResponse<String> resJwks = httpClient.send(reqJwks, HttpResponse.BodyHandlers.ofString());
        assertThat(resJwks.statusCode()).isEqualTo(200);
        assertThat(resJwks.body()).contains("\"keys\"");
    }
}
