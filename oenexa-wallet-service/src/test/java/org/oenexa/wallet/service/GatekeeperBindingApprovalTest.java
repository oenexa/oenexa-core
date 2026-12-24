package org.oenexa.wallet.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.util.AuditSignatureUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class GatekeeperBindingApprovalTest {
    private static final String BASE = "https://compliance.example.invalid";
    private static final String OWNER = UUID.randomUUID().toString();
    private static final String ADDRESS = "0x" + "ef".repeat(32);
    private static final String EVALUATION = "EVAL-12AB34CD";
    private static final String TOKEN = UUID.randomUUID().toString();
    private static final String AUDIT = UUID.randomUUID().toString() + UUID.randomUUID();
    private static final ObjectMapper JSON = new ObjectMapper();
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final GatekeeperBindingApproval gate = new GatekeeperBindingApproval(BASE, TOKEN, AUDIT, builder.build());
    private final Set<String> correlations = new HashSet<>();
    private int assessments;

    private void respond(Consumer<ObjectNode> change) {
        assessments++;
        server.expect(request -> {
            assertEquals(HttpMethod.POST, request.getMethod());
            assertEquals(BASE + "/api/v1/compliance/gatekeeper/assess", request.getURI().toString());
            assertTrue(("Bearer " + TOKEN).equals(request.getHeaders().getFirst("Authorization")));
        }).andRespond(request -> {
            var sent = JSON.readTree(((MockClientHttpRequest) request).getBodyAsBytes());
            String correlation = sent.path("correlationId").textValue();
            assertTrue(correlations.add(UUID.fromString(correlation).toString()));
            assertEquals(OWNER, sent.path("customerId").textValue());
            assertEquals(ADDRESS, sent.path("walletAddress").textValue());
            assertEquals("OENEXA", sent.path("network").textValue());
            assertEquals("ONXC", sent.path("currency").textValue());
            assertEquals("WALLET_BINDING", sent.path("financialAction").textValue());
            assertEquals(0, sent.path("amount").asInt(-1));
            String payload = "GATEKEEPER:" + EVALUATION + ":" + OWNER + ":WALLET_BINDING:DECISION=APPROVED:VIOLATIONS=0";
            ObjectNode root = JSON.createObjectNode().put("success", true);
            ObjectNode data = root.putObject("data");
            data.put("evaluationId", EVALUATION).put("entityId", OWNER).put("correlationId", correlation)
                    .put("decision", "APPROVED").put("approved", true).put("sanctionsScreeningPassed", true)
                    .put("pepScreeningPassed", true).put("kycLevel", "L2_VERIFIED").put("trustTier", "TRUSTED")
                    .put("trustScore", 950).put("fraudScore", 0).put("amlRiskScore", 0).put("blockchainRisk", "LOW")
                    .put("timestamp", Instant.now().toString()).put("auditSignature", AuditSignatureUtils.generateSignature(payload, AUDIT))
                    .putArray("violations");
            change.accept(root);
            return new MockClientHttpResponse(JSON.writeValueAsBytes(root), HttpStatus.OK);
        });
    }

    @Test
    @DisplayName("Given two wallet approvals, When assessed independently, Then each uses a fresh correlation and verifies its signed decision")
    void requiresFreshSignedAssessments() {
        // Given
        respond(root -> {});
        respond(root -> {});

        // When
        String first = gate.requireApproval(OWNER, ADDRESS);
        String second = gate.requireApproval(OWNER, ADDRESS);

        // Then
        assertEquals(EVALUATION, first);
        assertEquals(EVALUATION, second);
        assertEquals(2, correlations.size());
    }

    @Test
    @DisplayName("Given a malformed, stale, unsigned or denied decision, When the binding is assessed, Then the wallet refuses approval")
    void rejectsInvalidDecisions() {
        // Given
        respond(root -> root.put("success", "true"));
        respond(root -> root.remove("data"));
        respond(root -> root.withObject("/data").put("evaluationId", ""));
        respond(root -> root.withObject("/data").put("entityId", UUID.randomUUID().toString()));
        respond(root -> root.withObject("/data").put("correlationId", UUID.randomUUID().toString()));
        respond(root -> root.withObject("/data").put("approved", false));
        respond(root -> root.withObject("/data").put("decision", "REJECTED"));
        respond(root -> root.withObject("/data").put("sanctionsScreeningPassed", false));
        respond(root -> root.withObject("/data").put("pepScreeningPassed", false));
        respond(root -> root.withObject("/data").put("kycLevel", "L0_UNVERIFIED"));
        respond(root -> root.withObject("/data").put("trustTier", "RESTRICTED"));
        respond(root -> root.withObject("/data").put("trustScore", "950"));
        respond(root -> root.withObject("/data").put("trustScore", 1));
        respond(root -> root.withObject("/data").put("trustScore", 1001));
        respond(root -> root.withObject("/data").put("fraudScore", 800));
        respond(root -> root.withObject("/data").put("amlRiskScore", 800));
        respond(root -> root.withObject("/data").put("blockchainRisk", "CRITICAL"));
        respond(root -> root.withObject("/data").remove("violations"));
        respond(root -> root.withObject("/data").putArray("violations").add("denied"));
        respond(root -> root.withObject("/data").put("timestamp", Instant.EPOCH.toString()));
        respond(root -> root.withObject("/data").put("timestamp", "bad-time"));
        respond(root -> root.withObject("/data").put("timestamp", Instant.now().plusSeconds(600).toString()));
        respond(root -> root.withObject("/data").put("auditSignature", "invalid"));

        // When
        for (int attempt = 0; attempt < assessments; attempt++) {
            // Then
            assertThrows(SecurityException.class, () -> gate.requireApproval(OWNER, ADDRESS));
        }
        assertEquals(assessments, correlations.size());
    }

    @Test
    @DisplayName("Given an unavailable compliance service, When an error, redirect or malformed response arrives, Then binding fails closed")
    void rejectsTransportFailures() {
        // Given
        server.expect(request -> {}).andRespond(request -> new MockClientHttpResponse(new byte[0], HttpStatus.FOUND));
        server.expect(request -> {}).andRespond(request -> new MockClientHttpResponse(new byte[0], HttpStatus.BAD_GATEWAY));
        server.expect(request -> {}).andRespond(request -> new MockClientHttpResponse(new byte[]{'{', '}', '{', '}'}, HttpStatus.OK));
        server.expect(request -> {}).andRespond(request -> new MockClientHttpResponse(new byte[16_385], HttpStatus.OK));
        server.expect(request -> {}).andRespond(request -> { throw new IOException("unavailable"); });

        // When
        for (int attempt = 0; attempt < 5; attempt++) {
            // Then
            assertThrows(SecurityException.class, () -> gate.requireApproval(OWNER, ADDRESS));
        }
    }

    @Test
    @DisplayName("Given an invalid owner or native address, When requesting an assessment, Then the client rejects it without an outbound request")
    void validatesRequestIdentifiers() {
        // Given
        String invalidOwner = "not-a-uuid";
        String shortenedOwner = "0-0-0-0-1";

        // When
        var invalid = assertThrows(SecurityException.class, () -> gate.requireApproval(invalidOwner, ADDRESS));
        var shortened = assertThrows(SecurityException.class, () -> gate.requireApproval(shortenedOwner, ADDRESS));
        var wrongAddress = assertThrows(SecurityException.class, () -> gate.requireApproval(OWNER, "bad"));

        // Then
        assertEquals(invalid.getMessage(), shortened.getMessage());
        assertEquals(invalid.getMessage(), wrongAddress.getMessage());
        assertTrue(correlations.isEmpty());
    }

    @Test
    @DisplayName("Given missing credentials or an insecure URL, When the application starts, Then the wallet denies approvals before sending anything")
    void requiresProtectedConfiguration() {
        // Given
        var invalid = new String[][] {
                {"", TOKEN, AUDIT}, {"http://insecure.example.invalid", TOKEN, AUDIT},
                {"https:///missing-host", TOKEN, AUDIT}, {"https://user@example.invalid", TOKEN, AUDIT},
                {BASE + "?url=x", TOKEN, AUDIT}, {BASE + "#fragment", TOKEN, AUDIT},
                {"not a url", TOKEN, AUDIT}, {BASE, "", AUDIT}, {BASE, TOKEN, " "}
        };

        // When
        for (var config : invalid) {
            var unconfigured = new GatekeeperBindingApproval(config[0], config[1], config[2]);

            // Then
            assertThrows(SecurityException.class, () -> unconfigured.requireApproval(OWNER, ADDRESS));
        }
        assertTrue(correlations.isEmpty());
    }
}
