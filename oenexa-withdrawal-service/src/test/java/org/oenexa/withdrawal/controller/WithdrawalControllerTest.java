package org.oenexa.withdrawal.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.oenexa.withdrawal.dto.*;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("WithdrawalController Integration Tests")
class WithdrawalControllerTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/withdrawals";
    }

    private String userToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(10L)
                        .uuid(UUID.randomUUID().toString())
                        .email("user@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    private String adminToken() {
        return "Bearer " + tokenProvider.generateAccessToken(
                UserPrincipal.builder()
                        .id(1L)
                        .uuid(UUID.randomUUID().toString())
                        .email("admin@oenexa.com")
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .status(org.oenexa.common.constant.AccountStatus.ACTIVE)
                        .enabled(true)
                        .build()
        );
    }

    @Test
    @DisplayName("Given an authenticated owner, When an ONXC withdrawal is requested, Then the HTTP request is rejected")
    void deniesNativeWithdrawal() throws Exception {
        // Given
        var body = new RequestWithdrawalDto("owner", "ONXC", "OENEXA", "0x" + "a".repeat(64), BigDecimal.TEN, "123456");
        var request = HttpRequest.newBuilder(URI.create(getBaseUrl() + "/request"))
                .header("Authorization", userToken())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();

        // When
        var response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());

        // Then
        assertEquals(400, response.statusCode());
    }

    @Test
    @DisplayName("Given unauthenticated request, When withdrawals accessed, Then return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/pending"))
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(401, resp.statusCode());
    }

    @Test
    @DisplayName("Given regular user token, When pending review accessed, Then return 403 Forbidden")
    void testForbiddenForNonAdmin() throws Exception {
        // Given
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/pending"))
                .header("Authorization", userToken())
                .GET()
                .build();

        // When
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

        // Then
        assertEquals(403, resp.statusCode());
    }

    @Test
    @DisplayName("Submit withdrawal, manage whitelist, and query via HTTP with auth")
    void testWithdrawalLifecycleHttp() throws Exception {
        String userId = "http-with-user-" + UUID.randomUUID();

        // 1. POST /api/v1/withdrawals/whitelist (Add whitelisted address)
        AddWhitelistRequest wlReq = new AddWhitelistRequest(
            userId,
            "USDT",
            "TRC20",
            "TXYZ1234567890abcdef1234567890",
            "My Exchange Hot Wallet"
        );
        HttpRequest wlHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/whitelist"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(wlReq)))
            .build();

        HttpResponse<String> wlRes = httpClient.send(wlHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, wlRes.statusCode());
        WhitelistResponseDto wlDto = objectMapper.readValue(wlRes.body(), WhitelistResponseDto.class);
        assertEquals("USDT", wlDto.asset());

        // 2. GET /api/v1/withdrawals/whitelist/user/{userId}
        HttpRequest listWlHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/whitelist/user/" + userId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> listWlRes = httpClient.send(listWlHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listWlRes.statusCode());
        List<WhitelistResponseDto> wlList = objectMapper.readValue(
            listWlRes.body(),
            new TypeReference<List<WhitelistResponseDto>>() {}
        );
        assertEquals(1, wlList.size());

        // 3. POST /api/v1/withdrawals/request (Small withdrawal: 100 USDT)
        RequestWithdrawalDto withReq = new RequestWithdrawalDto(
            userId,
            "USDT",
            "TRC20",
            "TXYZ1234567890abcdef1234567890",
            new BigDecimal("100.00"),
            "123456"
        );
        HttpRequest withHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/request"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(withReq)))
            .build();

        HttpResponse<String> withRes = httpClient.send(withHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, withRes.statusCode());
        WithdrawalResponseDto withDto = objectMapper.readValue(withRes.body(), WithdrawalResponseDto.class);
        assertEquals(WithdrawalStatus.COMPLETED, withDto.status());
        assertEquals(new BigDecimal("99.00000000"), withDto.netAmount());
        assertNotNull(withDto.txHash());

        // 4. GET /api/v1/withdrawals/{withdrawalId}
        HttpRequest getWithHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/" + withDto.id()))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getWithRes = httpClient.send(getWithHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getWithRes.statusCode());
        WithdrawalResponseDto singleWith = objectMapper.readValue(getWithRes.body(), WithdrawalResponseDto.class);
        assertEquals(withDto.id(), singleWith.id());

        // 5. GET /api/v1/withdrawals/user/{userId}
        HttpRequest getUserWithHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/user/" + userId))
            .header("Authorization", userToken())
            .GET()
            .build();
        HttpResponse<String> getUserWithRes = httpClient.send(getUserWithHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getUserWithRes.statusCode());
        List<WithdrawalResponseDto> userWithList = objectMapper.readValue(
            getUserWithRes.body(),
            new TypeReference<List<WithdrawalResponseDto>>() {}
        );
        assertEquals(1, userWithList.size());
    }

    @Test
    @DisplayName("Large withdrawal pending admin review and approval via HTTP with admin auth")
    void testAdminApprovalHttp() throws Exception {
        String userId = "http-large-user-" + UUID.randomUUID();

        // Large withdrawal: 2 BTC ($137,000 > $10,000)
        RequestWithdrawalDto withReq = new RequestWithdrawalDto(
            userId,
            "BTC",
            "BITCOIN",
            "bc1qtestlargeaddressforadminapproval123",
            new BigDecimal("2.00000000"),
            "998877"
        );

        HttpRequest withHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/request"))
            .header("Content-Type", "application/json")
            .header("Authorization", userToken())
            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(withReq)))
            .build();

        HttpResponse<String> withRes = httpClient.send(withHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, withRes.statusCode());
        WithdrawalResponseDto withDto = objectMapper.readValue(withRes.body(), WithdrawalResponseDto.class);
        assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, withDto.status());
        assertTrue(withDto.requiresAdminApproval());

        // GET /api/v1/withdrawals/pending (Admin required)
        HttpRequest pendingHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/pending"))
            .header("Authorization", adminToken())
            .GET()
            .build();
        HttpResponse<String> pendingRes = httpClient.send(pendingHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pendingRes.statusCode());
        List<WithdrawalResponseDto> pendingList = objectMapper.readValue(
            pendingRes.body(),
            new TypeReference<List<WithdrawalResponseDto>>() {}
        );
        assertTrue(pendingList.stream().anyMatch(w -> w.id().equals(withDto.id())));

        // POST /api/v1/withdrawals/{id}/review (Approve)
        AdminReviewWithdrawalRequest reviewReq = new AdminReviewWithdrawalRequest(
            "admin-sec-ops",
            "APPROVE",
            "Institutional client verified"
        );

        HttpRequest reviewHttp = HttpRequest.newBuilder()
            .uri(URI.create(getBaseUrl() + "/" + withDto.id() + "/review"))
            .header("Content-Type", "application/json")
            .header("Authorization", adminToken())
            .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(reviewReq)))
            .build();

        HttpResponse<String> reviewRes = httpClient.send(reviewHttp, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, reviewRes.statusCode());
        WithdrawalResponseDto approvedDto = objectMapper.readValue(reviewRes.body(), WithdrawalResponseDto.class);
        assertEquals(WithdrawalStatus.COMPLETED, approvedDto.status());
        assertEquals("admin-sec-ops", approvedDto.adminApprovedBy());
        assertNotNull(approvedDto.txHash());
    }
}
