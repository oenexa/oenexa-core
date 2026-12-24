package org.oenexa.identity.controller;

import lombok.RequiredArgsConstructor;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class JwksController {

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;

    @Value("${oenexa.identity.base-url:https://id.oenexa.com}")
    private String defaultBaseUrl = "https://id.oenexa.com";

    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok(jwtTokenProvider.getJwkSet());
    }

    @GetMapping("/.well-known/openid-configuration")
    public ResponseEntity<Map<String, Object>> openidConfiguration() {
        String issuer = jwtProperties.getIssuer() != null && !jwtProperties.getIssuer().isBlank()
                ? jwtProperties.getIssuer()
                : defaultBaseUrl;
        String baseUrl = issuer.startsWith("http") ? issuer : defaultBaseUrl;

        Map<String, Object> config = new LinkedHashMap<>();
        config.put("issuer", issuer);
        config.put("authorization_endpoint", baseUrl + "/oauth2/authorize");
        config.put("token_endpoint", baseUrl + "/api/v1/auth/login");
        config.put("userinfo_endpoint", baseUrl + "/api/v1/users/me");
        config.put("jwks_uri", baseUrl + "/.well-known/jwks.json");
        config.put("response_types_supported", List.of("code", "token"));
        config.put("subject_types_supported", List.of("public"));
        config.put("id_token_signing_alg_values_supported", List.of("RS256"));
        config.put("pqc_signing_algorithms_supported", List.of("ML-DSA-65"));
        config.put("pqc_kem_algorithms_supported", List.of("ML-KEM-768"));
        config.put("pqc_wallet_binding_version", "v1");
        config.put("pqc_tls_hybrid_group", "X25519MLKEM768");
        config.put("scopes_supported", List.of("openid", "profile", "email", "wallet:read", "trade:write", "ai:use", "oengo:order"));
        return ResponseEntity.ok(config);
    }
}
