package org.oenexa.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;

    private volatile RSAPrivateKey cachedPrivateKey;
    private volatile RSAPublicKey cachedPublicKey;

    private SecretKey getSigningKey() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            return null;
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private synchronized void ensureRsaKeys() {
        if (cachedPublicKey != null || (!jwtProperties.isAsymmetricEnabled()
                && isBlank(jwtProperties.getPrivateKeyPem())
                && isBlank(jwtProperties.getPublicKeyPem()))) {
            return;
        }
        try {
            if (!isBlank(jwtProperties.getPrivateKeyPem())) {
                cachedPrivateKey = parsePrivateKey(jwtProperties.getPrivateKeyPem());
            }
            if (!isBlank(jwtProperties.getPublicKeyPem())) {
                cachedPublicKey = parsePublicKey(jwtProperties.getPublicKeyPem());
            }
            if (cachedPrivateKey == null && cachedPublicKey == null && jwtProperties.isAsymmetricEnabled()) {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                KeyPair kp = gen.generateKeyPair();
                cachedPrivateKey = (RSAPrivateKey) kp.getPrivate();
                cachedPublicKey = (RSAPublicKey) kp.getPublic();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize RSA keys for JWT signing", e);
        }
    }

    public String generateAccessToken(UserPrincipal userPrincipal) {
        ensureRsaKeys();
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", userPrincipal.getId());
        claims.put("uuid", userPrincipal.getUuid());
        claims.put("email", userPrincipal.getEmail());
        claims.put("typ", "access");
        List<String> roles = userPrincipal.getAuthorities() == null
                ? Collections.emptyList()
                : userPrincipal.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(r -> r != null && !r.isBlank())
                    .toList();
        claims.put("roles", roles);
        if (!isBlank(userPrincipal.getKycTier())) {
            claims.put("kyc_tier", userPrincipal.getKycTier());
        }
        if (userPrincipal.getAmr() != null && !userPrincipal.getAmr().isEmpty()) {
            claims.put("amr", List.copyOf(userPrincipal.getAmr()));
        }

        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .claims(claims)
                .subject(userPrincipal.getEmail())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + jwtProperties.getAccessTokenExpiration()));

        if (!isBlank(jwtProperties.getAudience())) {
            builder.audience().add(jwtProperties.getAudience()).and();
        }

        if (cachedPrivateKey != null) {
            return builder
                    .header().keyId(jwtProperties.getKeyId()).and()
                    .signWith(cachedPrivateKey, Jwts.SIG.RS256)
                    .compact();
        }

        SecretKey hmacKey = getSigningKey();
        if (hmacKey == null) {
            throw new IllegalStateException("Neither RSA private key nor HMAC JWT secret is configured");
        }
        return builder.signWith(hmacKey).compact();
    }

    public String generateRefreshToken(UserPrincipal userPrincipal) {
        ensureRsaKeys();
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .claim("uuid", userPrincipal.getUuid())
                .claim("typ", "refresh")
                .subject(userPrincipal.getEmail())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + jwtProperties.getRefreshTokenExpiration()));

        if (cachedPrivateKey != null) {
            return builder
                    .header().keyId(jwtProperties.getKeyId()).and()
                    .signWith(cachedPrivateKey, Jwts.SIG.RS256)
                    .compact();
        }

        SecretKey hmacKey = getSigningKey();
        if (hmacKey == null) {
            throw new IllegalStateException("Neither RSA private key nor HMAC JWT secret is configured");
        }
        return builder.signWith(hmacKey).compact();
    }

    public boolean validateToken(String token) {
        if (isBlank(token)) {
            return false;
        }
        try {
            extractClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public Claims extractClaims(String token) {
        ensureRsaKeys();
        if (cachedPublicKey != null) {
            try {
                return Jwts.parser()
                        .verifyWith(cachedPublicKey)
                        .build()
                        .parseSignedClaims(token)
                        .getPayload();
            } catch (Exception rsaEx) {
                if (!jwtProperties.isAllowLegacyHs256() || getSigningKey() == null) {
                    throw rsaEx;
                }
            }
        }
        SecretKey hmacKey = getSigningKey();
        if (hmacKey == null) {
            throw new IllegalStateException("No verification key available for JWT");
        }
        return Jwts.parser()
                .verifyWith(hmacKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String getUserIdFromToken(String token) {
        return extractClaims(token).getSubject();
    }

    public String getSubjectUuidFromToken(String token) {
        Claims claims = extractClaims(token);
        String uuid = claims.get("uuid", String.class);
        return !isBlank(uuid) ? uuid : claims.getSubject();
    }

    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String token) {
        Object rolesObj = extractClaims(token).get("roles");
        if (rolesObj instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return Collections.emptyList();
    }

    public String getKycTierFromToken(String token) {
        return extractClaims(token).get("kyc_tier", String.class);
    }

    public Map<String, Object> getJwkSet() {
        ensureRsaKeys();
        if (cachedPublicKey == null) {
            return Map.of("keys", List.of());
        }
        Map<String, Object> jwk = new LinkedHashMap<>();
        jwk.put("kty", "RSA");
        jwk.put("use", "sig");
        jwk.put("alg", "RS256");
        jwk.put("kid", jwtProperties.getKeyId());
        jwk.put("n", encodeUnsignedBigInt(cachedPublicKey.getModulus()));
        jwk.put("e", encodeUnsignedBigInt(cachedPublicKey.getPublicExponent()));
        return Map.of("keys", List.of(jwk));
    }

    private static String encodeUnsignedBigInt(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] trimmed = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, trimmed, 0, trimmed.length);
            bytes = trimmed;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static RSAPrivateKey parsePrivateKey(String pem) throws Exception {
        String sanitized = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] decoded = Base64.getDecoder().decode(sanitized);
        PrivateKey pk = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        return (RSAPrivateKey) pk;
    }

    private static RSAPublicKey parsePublicKey(String pem) throws Exception {
        String sanitized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] decoded = Base64.getDecoder().decode(sanitized);
        PublicKey pk = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        return (RSAPublicKey) pk;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
