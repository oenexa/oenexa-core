package org.oenexa.gateway.filter;

import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Edge JWT authentication filter. Blocks external /actuator access, strips spoofed identity/trust
 * headers on all routes, verifies non-refresh JWTs, and propagates verified identity headers
 * optionally signed with {@link GatewayTrustVerifier}.
 */
@Slf4j
@Component
public class JwtValidationFilter implements GlobalFilter, Ordered {

    private final JwtTokenProvider jwtTokenProvider;
    private final String gatewayTrustSecret;

    public JwtValidationFilter(JwtTokenProvider jwtTokenProvider) {
        this(jwtTokenProvider, "");
    }

    @Autowired
    public JwtValidationFilter(
            JwtTokenProvider jwtTokenProvider,
            @Value("${oenexa.gateway.trust-secret:}") String gatewayTrustSecret
    ) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.gatewayTrustSecret = gatewayTrustSecret != null ? gatewayTrustSecret : "";
    }

    @Override
    public int getOrder() {
        return -1;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        ServerHttpRequest.Builder requestBuilder = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Roles");
                    headers.remove("X-Oenexa-Sub");
                    headers.remove("X-Oenexa-Kyc-Tier");
                    headers.remove("X-Oenexa-Amr");
                    headers.remove("X-Oenexa-Token-Id");
                    headers.remove(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE);
                    headers.remove(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP);
                });

        if (path.startsWith("/actuator/") || "/actuator".equals(path)) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        if (path.startsWith("/api/v1/auth/") || path.startsWith("/.well-known/")) {
            return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String token = authHeader.substring(7);
        if (!jwtTokenProvider.validateToken(token)) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        Claims claims = jwtTokenProvider.extractClaims(token);
        if ("refresh".equalsIgnoreCase(claims.get("typ", String.class))) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String subject = claims.getSubject();
        String uuid = claims.get("uuid", String.class);
        String resolvedSub = (uuid != null && !uuid.isBlank()) ? uuid : (subject != null ? subject : "");
        String roles = joinClaimList(claims.get("roles"));
        String kycTier = claims.get("kyc_tier", String.class);
        String amr = joinClaimList(claims.get("amr"));
        String tokenId = claims.getId() != null ? claims.getId() : "";

        requestBuilder
                .header("X-User-Id", subject != null ? subject : resolvedSub)
                .header("X-Oenexa-Sub", resolvedSub)
                .header("X-User-Roles", roles)
                .header("X-Oenexa-Kyc-Tier", kycTier != null ? kycTier : "TIER0")
                .header("X-Oenexa-Amr", amr)
                .header("X-Oenexa-Token-Id", tokenId);

        if (!gatewayTrustSecret.isBlank()) {
            long ts = System.currentTimeMillis();
            String sig = GatewayTrustVerifier.signIdentityHeaders(
                    resolvedSub,
                    subject != null ? subject : resolvedSub,
                    roles,
                    ts,
                    gatewayTrustSecret
            );
            requestBuilder
                    .header(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(ts))
                    .header(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sig);
        }

        return chain.filter(exchange.mutate().request(requestBuilder.build()).build());
    }

    private static String joinClaimList(Object claimValue) {
        if (claimValue instanceof List<?> list) {
            return list.stream().map(String::valueOf).collect(Collectors.joining(","));
        }
        return "";
    }
}
