package org.oenexa.exchange.credentials;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.credentials.dto.ExchangeCredentialsResponse;
import org.oenexa.exchange.credentials.dto.RegisterExchangeCredentialsRequest;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsStatus;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("ExchangeCredentialsController Integration Tests")
class ExchangeCredentialsControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/exchanges/credentials";
    }

    private String adminToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(1L)
                        .uuid(UUID.randomUUID().toString())
                        .email("admin@oenexa.com")
                        .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(2L)
                        .uuid(UUID.randomUUID().toString())
                        .email("trader@oenexa.com")
                        .authorities(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    @Test
    @DisplayName("Given unauthenticated request, When credentials accessed, Then return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given regular user token, When credentials accessed, Then return 403 Forbidden")
    void testForbiddenForNonAdmin() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .header("Authorization", userToken())
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(403, resp.statusCode());
    }

    @Test
    @DisplayName("Given admin token, When credentials registered and validated, Then return active credentials")
    void testRegisterAndValidateCredentials() throws Exception {
        // Given
        RegisterExchangeCredentialsRequest registerReq = new RegisterExchangeCredentialsRequest(
                ExchangeId.BINANCE,
                "Prod-Binance-Main",
                "binance-key-998877665544",
                "binance-secret-112233445566",
                null,
                false
        );
        String json = objectMapper.writeValueAsString(registerReq);

        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl()))
                .header("Content-Type", "application/json")
                .header("Authorization", adminToken())
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        // When
        HttpResponse<String> postResp = httpClient.send(postReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, postResp.statusCode());
        ExchangeCredentialsResponse registered = objectMapper.readValue(postResp.body(), ExchangeCredentialsResponse.class);
        assertNotNull(registered.id());
        assertEquals("Prod-Binance-Main", registered.accountLabel());
        assertTrue(registered.maskedApiKey().startsWith("bina"));
        assertTrue(registered.maskedApiKey().endsWith("5544"));

        // When validating
        HttpRequest valReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/" + registered.id() + "/validate"))
                .header("Authorization", adminToken())
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> valResp = httpClient.send(valReq, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(200, valResp.statusCode());
        ExchangeCredentialsResponse validated = objectMapper.readValue(valResp.body(), ExchangeCredentialsResponse.class);
        assertEquals(ExchangeCredentialsStatus.ACTIVE, validated.status());
        assertTrue(validated.tradingEnabled());

        // When listing
        HttpRequest listReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "?exchangeId=BINANCE"))
                .header("Authorization", adminToken())
                .GET()
                .build();
        HttpResponse<String> listResp = httpClient.send(listReq, HttpResponse.BodyHandlers.ofString());

        assertEquals(200, listResp.statusCode());
        List<ExchangeCredentialsResponse> list = objectMapper.readValue(listResp.body(), new TypeReference<>() {});
        assertFalse(list.isEmpty());
    }
}
