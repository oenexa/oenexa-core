package org.oenexa.monitoring.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.dto.DepositTrackingResponse;
import org.oenexa.monitoring.dto.SimulateDepositRequest;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.repository.BlockchainDepositRepository;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@DisplayName("DepositController Integration Tests")
class DepositControllerTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    @Autowired
    private BlockchainDepositRepository depositRepository;

    @Autowired
    private MonitoredAddressRepository addressRepository;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/v1/deposits";
    }

    @BeforeEach
    void setUp() {
        depositRepository.deleteAll();
        addressRepository.deleteAll();
    }

    @Test
    @DisplayName("POST /api/v1/deposits/simulate - simulate incoming crypto deposit and verify state transition")
    void testSimulateDeposit() throws Exception {
        SimulateDepositRequest req = SimulateDepositRequest.builder()
                .blockchain("ETHEREUM")
                .currency("USDT")
                .amount(new BigDecimal("5000.00"))
                .destinationAddress("0xuserdepositdestinationethereum123456")
                .senderAddress("0xexternalcustody123456")
                .txHash("0xsimulate-tx-9988776655")
                .blockNumber(20000000L)
                .confirmationCount(1)
                .build();

        String body = objectMapper.writeValueAsString(req);
        HttpRequest postReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/simulate"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> postRes = httpClient.send(postReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, postRes.statusCode());

        DepositTrackingResponse deposit = objectMapper.readValue(postRes.body(), DepositTrackingResponse.class);
        assertEquals("0xsimulate-tx-9988776655", deposit.getTxHash());
        assertEquals("USDT", deposit.getCurrency());
        assertEquals(DepositStatus.PENDING, deposit.getStatus());
        assertEquals(1, deposit.getConfirmationCount());
        assertEquals(12, deposit.getRequiredConfirmations());

        // GET /api/v1/deposits/tx/{txHash}
        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/tx/0xsimulate-tx-9988776655"))
                .GET()
                .build();

        HttpResponse<String> getRes = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getRes.statusCode());
        DepositTrackingResponse fetched = objectMapper.readValue(getRes.body(), DepositTrackingResponse.class);
        assertEquals(deposit.getDepositId(), fetched.getDepositId());

        // Advance confirmations: POST /api/v1/deposits/tx/{txHash}/confirm?currentBlockNumber=20000015
        HttpRequest confirmReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/tx/0xsimulate-tx-9988776655/confirm?currentBlockNumber=20000015"))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> confirmRes = httpClient.send(confirmReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, confirmRes.statusCode());
        DepositTrackingResponse confirmed = objectMapper.readValue(confirmRes.body(), DepositTrackingResponse.class);
        assertEquals(DepositStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(16, confirmed.getConfirmationCount());
        assertNotNull(confirmed.getConfirmedAt());
    }

    @Test
    @DisplayName("GET /api/v1/deposits/tx/UNKNOWN - returns 404")
    void testGetUnknownDeposit() throws Exception {
        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(getBaseUrl() + "/tx/0xUNKNOWN-TX"))
                .GET()
                .build();

        HttpResponse<String> getRes = httpClient.send(getReq, HttpResponse.BodyHandlers.ofString());
        assertEquals(404, getRes.statusCode());
    }
}
