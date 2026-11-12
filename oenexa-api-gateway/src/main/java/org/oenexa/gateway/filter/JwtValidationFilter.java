package org.oenexa.gateway.filter;

import io.jsonwebtoken.Claims;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Locale;

@Component
public class JwtValidationFilter implements GlobalFilter, Ordered {

    private final JwtTokenProvider jwtTokenProvider;

    public JwtValidationFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Always strip untrusted client identity headers at the gateway edge
        var sanitizedRequestBuilder = exchange.getRequest().mutate()
                .headers(headers -> List.copyOf(headers.headerNames()).stream()
                        .filter(name -> {
                            String lower = name.toLowerCase(Locale.ROOT);
                            return lower.startsWith("x-user-") || lower.startsWith("x-oenexa-");
                        })
                        .forEach(headers::remove));

        // Block external access to Spring Boot Actuator endpoints at the edge
        if (path.startsWith("/actuator/") || path.equals("/actuator")) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        // Skip auth check for public identity/discovery endpoints
        if (path.startsWith("/api/v1/auth/") || path.startsWith("/.well-known/")) {
            return chain.filter(exchange.mutate().request(sanitizedRequestBuilder.build()).build());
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

        String userId = claims.getSubject();
        String subUuid = claims.get("uuid", String.class);
        String effectiveSub = (subUuid != null && !subUuid.isBlank()) ? subUuid : userId;

        Object rawRoles = claims.get("roles");
        String rolesHeader = rawRoles instanceof List<?> list
                ? String.join(",", list.stream().map(String::valueOf).toList())
                : "";

        String kycTier = claims.get("kyc_tier", String.class);
        Object rawAmr = claims.get("amr");
        String amrHeader = rawAmr instanceof List<?> list
                ? String.join(",", list.stream().map(String::valueOf).toList())
                : (rawAmr instanceof String s ? s : "");
        String tokenId = claims.getId();

        // Pass verified identity claims to downstream microservices via trusted gateway headers
        if (userId != null) {
            sanitizedRequestBuilder.header("X-User-Id", userId);
        }
        if (effectiveSub != null) {
            sanitizedRequestBuilder.header("X-Oenexa-Sub", effectiveSub);
        }
        if (!rolesHeader.isBlank()) {
            sanitizedRequestBuilder.header("X-User-Roles", rolesHeader);
        }
        if (kycTier != null && !kycTier.isBlank()) {
            sanitizedRequestBuilder.header("X-Oenexa-Kyc-Tier", kycTier);
        }
        if (!amrHeader.isBlank()) {
            sanitizedRequestBuilder.header("X-Oenexa-Amr", amrHeader);
        }
        if (tokenId != null && !tokenId.isBlank()) {
            sanitizedRequestBuilder.header("X-Oenexa-Token-Id", tokenId);
        }

        ServerWebExchange modifiedExchange = exchange.mutate()
                .request(sanitizedRequestBuilder.build())
                .build();

        return chain.filter(modifiedExchange);
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
