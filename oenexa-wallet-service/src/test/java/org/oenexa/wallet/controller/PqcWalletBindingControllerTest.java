package org.oenexa.wallet.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;
import org.oenexa.wallet.dto.RegisterRequest;
import org.oenexa.wallet.service.AuthService;
import org.oenexa.wallet.service.PqcBindingApproval;
import org.oenexa.wallet.service.PqcWalletBindingService.IssueBindingChallengeRequest;
import org.oenexa.wallet.service.PqcWalletBindingService.VerifyBindingRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.EncodedKeySpec;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class PqcWalletBindingControllerTest {

    private static final String ALGORITHM = PqcWalletAddressVerifier.ML_DSA_65;
    private static final HexFormat HEX = HexFormat.of();
    private static final AtomicInteger RPC_REQUESTS = new AtomicInteger();
    private static final String DENIED = UUID.randomUUID().toString();
    private static final String REVOKED = UUID.randomUUID().toString();
    private static final AtomicInteger REVOKED_ATTEMPTS = new AtomicInteger();

    @TestConfiguration(proxyBeanMethods = false)
    static class TestApprovals {
        @Bean
        @Primary
        PqcBindingApproval testApproval() {
            return (ownerId, address) -> {
                if (DENIED.equals(ownerId) || (REVOKED.equals(ownerId) && REVOKED_ATTEMPTS.incrementAndGet() > 1)) {
                    throw new SecurityException("Denied by test gatekeeper");
                }
                return "EVAL-" + UUID.randomUUID();
            };
        }
    }
    private static HttpServer node;
    private static KeyPair keyPair;
    private static String rawPublicKey;
    private static final String ROLE = "ROLE_USER";
    private static final String SUBJECT_EMAIL = "binding@example.test";
    private static final String PUBLIC_KEY = "0x" + "ab".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);
    private static final String ADDRESS = PqcWalletAddressVerifier.deriveCanonicalAddress(PUBLIC_KEY);
    private final String owner = UUID.randomUUID().toString();
    private final HttpClient client = HttpClient.newHttpClient();
    @LocalServerPort private int port;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private ObjectMapper mapper;
    @Autowired private AuthService authService;
    @Autowired private PqcWalletBindingController controller;
    @Value("${oenexa.gateway.trust-secret}") private String gatewaySecret;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("oenexa.node.rpc.url", () -> "http://127.0.0.1:" + node.getAddress().getPort());
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:wallet_binding_http;DB_CLOSE_DELAY=-1");
    }

    @BeforeAll
    static void startNodeFixture() throws Exception {
        keyPair = KeyPairGenerator.getInstance(ALGORITHM).generateKeyPair();
        byte[] raw = KeyFactory.getInstance(ALGORITHM).getKeySpec(keyPair.getPublic(), EncodedKeySpec.class).getEncoded();
        assertEquals(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES, raw.length);
        rawPublicKey = "0x" + HEX.formatHex(raw);
        ObjectMapper json = new ObjectMapper();
        node = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        node.createContext("/", exchange -> {
            try (exchange) {
                var call = json.readTree(exchange.getRequestBody());
                var params = call.path("params");
                String submittedKey = params.path("publicKeyHex").asText();
                var input = new EncodedKeySpec(HEX.parseHex(unprefixed(submittedKey))) {
                    public String getFormat() { return "RAW"; }
                };
                Signature verifier = Signature.getInstance(ALGORITHM);
                verifier.initVerify(KeyFactory.getInstance(ALGORITHM).generatePublic(input));
                verifier.update(params.path("challengeMessage").asText().getBytes(StandardCharsets.UTF_8));
                boolean valid = "onxc_verifyWalletBindingSignature".equals(call.path("method").asText())
                        && verifier.verify(HEX.parseHex(unprefixed(params.path("signatureHex").asText())));
                RPC_REQUESTS.incrementAndGet();
                byte[] response = json.writeValueAsBytes(Map.of("jsonrpc", "2.0", "id", call.path("id"),
                        "result", Map.of("valid", valid, "canonicalAddress", PqcWalletAddressVerifier.deriveCanonicalAddress(submittedKey),
                                "algorithm", ALGORITHM, "bindingVersion", "v1")));
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            } catch (java.security.GeneralSecurityException ex) {
                throw new IOException(ex);
            }
        });
        node.start();
    }

    @AfterAll
    static void stopNodeFixture() {
        if (node != null) {
            node.stop(0);
        }
    }

    private static String unprefixed(String hex) {
        return hex.startsWith("0x") ? hex.substring(2) : hex;
    }

    @Test
    @DisplayName("Given denied compliance approval, When an owner requests a challenge, Then no challenge is issued")
    void deniesUnapprovedChallenge() throws Exception {
        // Given
        var claim = new IssueBindingChallengeRequest(DENIED, PUBLIC_KEY, ADDRESS, ALGORITHM, "v1");

        // When
        var response = post("/challenge", claim, accessToken(DENIED));

        // Then
        assertEquals(403, response.statusCode());
    }

    @Test
    @DisplayName("Given revoked approval after issuance, When the wallet signs a valid proof, Then the proof is consumed and the binding denied")
    void verifiesApprovalAgainBeforePersistence() throws Exception {
        // Given
        var pair = KeyPairGenerator.getInstance(ALGORITHM).generateKeyPair();
        var raw = KeyFactory.getInstance(ALGORITHM).getKeySpec(pair.getPublic(), EncodedKeySpec.class).getEncoded();
        var key = HEX.formatHex(raw);
        var claim = new IssueBindingChallengeRequest(REVOKED, key,
                PqcWalletAddressVerifier.deriveCanonicalAddress(key), ALGORITHM, "v1");
        var token = accessToken(REVOKED);
        var issued = post("/challenge", claim, token);
        assertEquals(201, issued.statusCode());
        var challenge = mapper.readTree(issued.body()).path("data");
        var signer = Signature.getInstance(ALGORITHM);
        signer.initSign(pair.getPrivate());
        signer.update(challenge.path("challengeMessage").asText().getBytes(StandardCharsets.UTF_8));
        var proof = new VerifyBindingRequest(challenge.path("challengeId").asText(), REVOKED,
                key, HEX.formatHex(signer.sign()));

        // When
        var denied = post("/verify", proof, token);

        // Then
        assertEquals(403, denied.statusCode());
        assertEquals(2, REVOKED_ATTEMPTS.get());
        assertEquals(409, post("/verify", proof, token).statusCode());
        var listed = send(gatewayRequest(REVOKED, REVOKED));
        assertEquals(200, listed.statusCode());
        assertEquals(0, mapper.readTree(listed.body()).path("total").intValue());
    }

    @Test
    @DisplayName("Given a signed challenge, When only its authenticated owner verifies it, Then the canonical binding is listed once and replay fails")
    void persistsOnlyAfterOwnersSignature() throws Exception {
        // Given
        String token = accessToken(owner);
        var claim = new IssueBindingChallengeRequest(owner, rawPublicKey,
                PqcWalletAddressVerifier.deriveCanonicalAddress(rawPublicKey), ALGORITHM, "v1");
        var issued = post("/challenge", claim, token);
        assertEquals(201, issued.statusCode());
        var challenge = mapper.readTree(issued.body()).path("data");
        assertEquals(owner, challenge.path("ownerUserId").asText());
        Signature signer = Signature.getInstance(ALGORITHM);
        signer.initSign(keyPair.getPrivate());
        signer.update(challenge.path("challengeMessage").asText().getBytes(StandardCharsets.UTF_8));
        var proof = new VerifyBindingRequest(challenge.path("challengeId").asText(), owner, rawPublicKey,
                "0x" + HEX.formatHex(signer.sign()));
        int requestsBefore = RPC_REQUESTS.get();

        // When
        var other = post("/verify", proof, accessToken(UUID.randomUUID().toString()));
        var verified = post("/verify", proof, token);
        var replay = post("/verify", proof, token);
        var duplicate = post("/challenge", claim, token);
        var listed = send(gatewayRequest(owner, owner));

        // Then
        assertEquals(403, other.statusCode());
        assertEquals(201, verified.statusCode());
        assertEquals(409, replay.statusCode());
        assertEquals(409, duplicate.statusCode());
        assertEquals(200, listed.statusCode());
        assertEquals(requestsBefore + 1, RPC_REQUESTS.get());
        var bindings = mapper.readTree(listed.body()).path("data");
        assertEquals(1, bindings.size());
        assertEquals(claim.canonicalAddress(), bindings.get(0).path("canonicalAddress").asText());
        assertEquals(owner, bindings.get(0).path("userId").asText());
    }

    @Test
    @DisplayName("Given the authenticated owner, When invalid challenge or proof data is submitted, Then the request is rejected")
    void rejectsMalformedChallengeAndProof() throws Exception {
        // Given
        String token = accessToken(owner);
        var challenge = new IssueBindingChallengeRequest(owner, PUBLIC_KEY, ADDRESS, ALGORITHM, "v1");
        var issued = post("/challenge", challenge, token);
        assertEquals(201, issued.statusCode());
        String id = mapper.readTree(issued.body()).path("data").path("challengeId").asText();

        // When
        var malformed = post("/challenge", new IssueBindingChallengeRequest(owner, PUBLIC_KEY, "bad", ALGORITHM, "v1"), token);
        var missing = post("/verify", new VerifyBindingRequest(null, owner, PUBLIC_KEY, "0xbad"), token);
        var invalid = post("/verify", new VerifyBindingRequest(id, owner, PUBLIC_KEY, "0xbad"), token);

        // Then
        assertEquals(400, malformed.statusCode());
        assertEquals(400, missing.statusCode());
        assertEquals(403, invalid.statusCode());
    }

    @Test
    @DisplayName("Given another account's UUID, When a bearer requests a challenge, verification or listing, Then each request is forbidden")
    void deniesOtherAccountsBeforeServiceInvocation() throws Exception {
        // Given
        String other = UUID.randomUUID().toString();
        String token = accessToken(owner);
        var claim = new IssueBindingChallengeRequest(other, PUBLIC_KEY, ADDRESS, "ML-DSA-65", "v1");
        var proof = new VerifyBindingRequest("unknown-challenge", other, PUBLIC_KEY, "0xbad");

        // When
        var issue = post("/challenge", claim, token);
        var verify = post("/verify", proof, token);
        var list = send(bearer("/bindings?userId=" + other, token).header("X-Oenexa-Sub", other));

        // Then
        assertEquals(403, issue.statusCode());
        assertEquals(403, verify.statusCode());
        assertEquals(403, list.statusCode());
    }

    @Test
    @DisplayName("Given no trusted authentication, When the binding controller is called directly, Then it denies access")
    void deniesMissingOrUnauthenticatedPrincipals() {
        // Given
        var unverified = UsernamePasswordAuthenticationToken.unauthenticated(owner, null);

        // When
        var absent = assertThrows(SecurityException.class, () -> controller.listBindings(owner, null));
        var untrusted = assertThrows(SecurityException.class, () -> controller.listBindings(owner, unverified));

        // Then
        assertEquals(absent.getMessage(), untrusted.getMessage());
    }

    @Test
    @DisplayName("Given an identity without a verified UUID, When listing bindings, Then unsigned, email-only and malformed identities fail closed")
    void deniesMissingOrInvalidIdentities() throws Exception {
        // Given
        String path = "/bindings?userId=" + owner;
        String legacyToken = authService.register(new RegisterRequest(SUBJECT_EMAIL, UUID.randomUUID().toString())).getToken();

        // When
        var anonymous = send(request(path).header("X-Oenexa-Sub", owner).header("X-User-Id", owner));
        var emailOnly = send(bearer("/bindings?userId=" + SUBJECT_EMAIL, accessToken(null)));
        var malformed = send(bearer("/bindings?userId=invalid", accessToken("invalid")));
        var local = send(bearer(path, legacyToken).header("X-Oenexa-Sub", owner));

        // Then
        assertEquals(401, anonymous.statusCode());
        assertEquals(403, emailOnly.statusCode());
        assertEquals(403, malformed.statusCode());
        assertEquals(403, local.statusCode());
    }

    @Test
    @DisplayName("Given signed gateway headers, When listing bindings, Then only the signed platform subject can be requested")
    void checksSignedGatewaySubject() throws Exception {
        // Given
        String other = UUID.randomUUID().toString();

        // When
        var ownList = send(gatewayRequest(owner, owner));
        var otherList = send(gatewayRequest(owner, other));
        var emailList = send(gatewayRequest(SUBJECT_EMAIL, SUBJECT_EMAIL));

        // Then
        assertEquals(200, ownList.statusCode());
        assertEquals(403, otherList.statusCode());
        assertEquals(403, emailList.statusCode());
    }

    private String accessToken(String uuid) {
        return tokens.generateAccessToken(UserPrincipal.builder().uuid(uuid).email(SUBJECT_EMAIL)
                .authorities(List.of(new SimpleGrantedAuthority(ROLE))).enabled(true).build());
    }

    private HttpRequest.Builder gatewayRequest(String subject, String userId) {
        long now = System.currentTimeMillis();
        String signature = GatewayTrustVerifier.signIdentityHeaders(subject, SUBJECT_EMAIL, ROLE, now, gatewaySecret);
        return request("/bindings?userId=" + userId).header("X-Oenexa-Sub", subject)
                .header("X-User-Id", SUBJECT_EMAIL).header("X-User-Roles", ROLE)
                .header(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, Long.toString(now))
                .header(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, signature);
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/wallets/pqc" + path));
    }

    private HttpRequest.Builder bearer(String path, String token) {
        return request(path).header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> post(String path, Object body, String token) throws IOException, InterruptedException {
        return send(bearer(path, token).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
