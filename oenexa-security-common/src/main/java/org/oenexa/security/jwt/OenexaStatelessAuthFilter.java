package org.oenexa.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.security.config.SecurityConstants;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Stateless downstream microservice authentication filter supporting:
 * 1) Direct Bearer JWT verification via {@link JwtTokenProvider}, and
 * 2) Cryptographically signed API-Gateway identity assertions via {@link GatewayTrustVerifier}.
 * Unsigned forwarded identity headers are never trusted.
 */
@Slf4j
public class OenexaStatelessAuthFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final String gatewayTrustSecret;

    public OenexaStatelessAuthFilter(JwtTokenProvider jwtTokenProvider, String gatewayTrustSecret) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.gatewayTrustSecret = gatewayTrustSecret;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            boolean authenticatedFromJwt = tryAuthenticateBearerJwt(request);
            if (!authenticatedFromJwt) {
                tryAuthenticateSignedGatewayHeaders(request);
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean tryAuthenticateBearerJwt(HttpServletRequest request) {
        if (jwtTokenProvider == null) {
            return false;
        }
        String authHeader = request.getHeader(SecurityConstants.HEADER_STRING);
        if (authHeader == null || !authHeader.startsWith(SecurityConstants.TOKEN_PREFIX)) {
            return false;
        }
        String token = authHeader.substring(SecurityConstants.TOKEN_PREFIX.length());
        try {
            if (!jwtTokenProvider.validateToken(token)) {
                return false;
            }
            var claims = jwtTokenProvider.extractClaims(token);
            String tokenType = claims.get("typ", String.class);
            if ("REFRESH".equalsIgnoreCase(tokenType)) {
                return false;
            }
            String userId = claims.getSubject();
            String uuid = claims.get("uuid", String.class);
            String kycTier = claims.get("kyc_tier", String.class);
            List<String> roles = jwtTokenProvider.getRolesFromToken(token);
            List<GrantedAuthority> authorities = roles.stream()
                    .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                    .toList();

            UserPrincipal principal = UserPrincipal.builder()
                    .email(userId)
                    .uuid(uuid)
                    .kycTier(kycTier)
                    .authorities(authorities)
                    .enabled(true)
                    .status(AccountStatus.ACTIVE)
                    .build();

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(principal, null, authorities);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            return true;
        } catch (Exception ex) {
            log.debug("Bearer JWT authentication skipped: {}", ex.getMessage());
            return false;
        }
    }

    private void tryAuthenticateSignedGatewayHeaders(HttpServletRequest request) {
        String sub = request.getHeader("X-Oenexa-Sub");
        String userId = request.getHeader("X-User-Id");
        String rolesHeader = request.getHeader("X-User-Roles");
        String kycTier = request.getHeader("X-Oenexa-Kyc-Tier");
        String timestamp = request.getHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP);
        String signature = request.getHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE);

        boolean valid = GatewayTrustVerifier.verifyIdentityHeaders(
                sub, userId, rolesHeader, timestamp, signature, gatewayTrustSecret, System.currentTimeMillis());
        if (!valid) {
            return;
        }

        List<GrantedAuthority> authorities = (rolesHeader == null || rolesHeader.isBlank())
                ? List.of()
                : Arrays.stream(rolesHeader.split(","))
                        .map(String::trim)
                        .filter(r -> !r.isEmpty())
                        .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                        .toList();

        UserPrincipal principal = UserPrincipal.builder()
                .uuid(sub)
                .email(userId != null && !userId.isBlank() ? userId : sub)
                .kycTier(kycTier)
                .authorities(authorities)
                .enabled(true)
                .status(AccountStatus.ACTIVE)
                .build();

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
