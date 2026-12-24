package org.oenexa.wallet.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.IntNode;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.security.pqc.HybridTlsClient;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Checks the Compliance Platform's signed WALLET_BINDING assessment. The server signs the
 * evaluation ID, customer, action, decision and violation count. The other fields, including
 * request correlation, rely on authenticated TLS. This decision never permits moving funds.
 */
@Component
public final class GatekeeperBindingApproval implements PqcBindingApproval {
    private static final Logger log = LoggerFactory.getLogger(GatekeeperBindingApproval.class);
    private static final String ACTION = "WALLET_BINDING";
    private static final String ASSESS_PATH = "/api/v1/compliance/gatekeeper/assess";
    private static final Pattern EVALUATION_ID = Pattern.compile("EVAL-[0-9A-F]{8}");
    private static final Set<String> VERIFIED_LEVELS = Set.of("L2_VERIFIED", "L3_ENHANCED", "L4_INSTITUTIONAL");
    private static final Duration MAX_CLOCK_SKEW = Duration.ofSeconds(30);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final int MAX_RESPONSE_BYTES = 16_384;
    private static final ObjectReader JSON = new ObjectMapper().reader().with(
            DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private final String baseUrl;
    private final String serviceToken;
    private final String auditSecret;
    private final RestClient client;

    @Autowired
    public GatekeeperBindingApproval(
            @Value("${oenexa.compliance.base-url:${OENEXA_COMPLIANCE_BASE_URL:}}") String baseUrl,
            @Value("${oenexa.compliance.service-token:${OENEXA_COMPLIANCE_SERVICE_TOKEN:}}") String serviceToken,
            @Value("${oenexa.audit.hmac-secret:${OENEXA_AUDIT_HMAC_SECRET:}}") String auditSecret) {
        this(baseUrl, serviceToken, auditSecret, complianceClient());
    }

    private static RestClient complianceClient() {
        var requests = new JdkClientHttpRequestFactory(HybridTlsClient.create());
        requests.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder().requestFactory(requests).build();
    }

    GatekeeperBindingApproval(String baseUrl, String serviceToken, String auditSecret, RestClient client) {
        this.baseUrl = baseUrl;
        this.serviceToken = serviceToken;
        this.auditSecret = auditSecret;
        this.client = client;
    }

    @Override
    public String requireApproval(String ownerUuid, String address) {
        String correlation = UUID.randomUUID().toString();
        try {
            if (!UUID.fromString(ownerUuid).toString().equals(ownerUuid) || !PqcWalletAddressVerifier.isCanonicalAddress(address)) {
                throw new SecurityException("Invalid wallet identifiers");
            }
            URI base = URI.create(baseUrl);
            if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null || base.getUserInfo() != null
                    || base.getQuery() != null || base.getFragment() != null || serviceToken.isBlank() || auditSecret.isBlank()) {
                throw new SecurityException("Incomplete compliance configuration");
            }
            return client.post().uri(base.resolve(ASSESS_PATH))
                    .headers(headers -> headers.setBearerAuth(serviceToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(Map.of("customerId", ownerUuid, "financialAction", ACTION, "amount", 0,
                            "currency", "ONXC", "network", "OENEXA", "walletAddress", address, "correlationId", correlation))
                    .exchange((request, response) -> {
                        if (response.getStatusCode().value() != HttpStatus.OK.value()) {
                            throw new SecurityException("Compliance service denied assessment");
                        }
                        byte[] bytes = response.getBody().readNBytes(MAX_RESPONSE_BYTES + 1);
                        if (bytes.length > MAX_RESPONSE_BYTES) {
                            throw new SecurityException("Oversized compliance reply");
                        }
                        return validate(JSON.readTree(bytes), ownerUuid, correlation);
                    });
        } catch (RuntimeException failure) {
            // HTTP and parsing exceptions can include a response, URI or credentials. Never forward them.
            log.warn("event=PQC_COMPLIANCE_DENIED correlationId={} reason={}", correlation, failure.getClass().getSimpleName());
            throw new SecurityException("Wallet binding approval unavailable");
        }
    }

    private String validate(JsonNode root, String ownerUuid, String correlation) {
        JsonNode data = root.path("data");
        String evaluation = data.path("evaluationId").asText();
        if (!BooleanNode.TRUE.equals(root.path("success"))
                || !EVALUATION_ID.matcher(evaluation).matches()
                || !ownerUuid.equals(data.path("entityId").textValue())
                || !correlation.equals(data.path("correlationId").textValue())
                || !BooleanNode.TRUE.equals(data.path("approved"))
                || !"APPROVED".equals(data.path("decision").textValue())
                || !passedScreening(data)
                || Duration.between(Instant.parse(data.path("timestamp").asText()), Instant.now()).abs().compareTo(MAX_CLOCK_SKEW) > 0) {
            throw new SecurityException("Compliance decision denied");
        }
        String payload = "GATEKEEPER:" + evaluation + ":" + ownerUuid + ":" + ACTION + ":DECISION=APPROVED:VIOLATIONS=0";
        if (!AuditSignatureUtils.verifySignature(payload, data.path("auditSignature").textValue(), auditSecret)) {
            throw new SecurityException("Invalid assessment signature");
        }
        return evaluation;
    }

    // The current ComplianceEvaluationResult.approved response carries zero fraud and AML
    // scores and a LOW chain risk. Reject missing fields and contradictory approval signals.
    private static boolean passedScreening(JsonNode data) {
        JsonNode trustScore = data.path("trustScore");
        return BooleanNode.TRUE.equals(data.path("sanctionsScreeningPassed"))
                && BooleanNode.TRUE.equals(data.path("pepScreeningPassed"))
                && VERIFIED_LEVELS.contains(data.path("kycLevel").asText())
                && trustScore.isInt() && trustScore.intValue() >= TrustTier.LOW_RISK.getMinScore()
                && trustScore.intValue() <= TrustTier.TRUSTED.getMaxScore()
                && TrustTier.fromScore(trustScore.intValue()).name().equals(data.path("trustTier").textValue())
                && IntNode.valueOf(0).equals(data.path("fraudScore"))
                && IntNode.valueOf(0).equals(data.path("amlRiskScore"))
                && "LOW".equals(data.path("blockchainRisk").textValue())
                && data.path("violations").isArray() && data.path("violations").isEmpty();
    }
}
