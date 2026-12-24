package org.oenexa.wallet.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Authenticates Wallet Service requests using either:
 * 1) Platform RS256/HS256 Bearer JWTs via {@link JwtTokenProvider},
 * 2) Legacy local-user HMAC JWTs via {@link JwtUtil}, or
 * 3) Cryptographically HMAC-signed API Gateway headers via {@link GatewayTrustVerifier}.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Pattern SUBJECT_UUID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    /** Retains web request metadata and the verified platform subject independently of mutable email. */
    public static final class WalletAuthenticationDetails extends WebAuthenticationDetails {
        private final String subjectUuid;

        private WalletAuthenticationDetails(HttpServletRequest request, String subjectUuid) {
            super(request);
            this.subjectUuid = subjectUuid;
        }

        public String subjectUuid() {
            return subjectUuid;
        }
    }

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;
    private final JwtTokenProvider jwtTokenProvider;
    private final String gatewayTrustSecret;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, UserDetailsService userDetailsService) {
        this(jwtUtil, userDetailsService, null, "");
    }

    @Autowired
    public JwtAuthenticationFilter(
            JwtUtil jwtUtil,
            UserDetailsService userDetailsService,
            @Autowired(required = false) JwtTokenProvider jwtTokenProvider,
            @Value("${oenexa.gateway.trust-secret:}") String gatewayTrustSecret
    ) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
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
            boolean authenticated = tryAuthenticateBearer(request);
            if (!authenticated) {
                tryAuthenticateSignedGatewayHeaders(request);
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean tryAuthenticateBearer(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return false;
        }
        String jwt = authHeader.substring(7);
        if (tryPlatformTokenProvider(jwt, request)) {
            return true;
        }
        try {
            String userEmail = jwtUtil.extractUsername(jwt);
            if (userEmail != null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(userEmail);
                if (jwtUtil.validateToken(jwt, userDetails)) {
                    setAuthentication(userDetails, userDetails.getAuthorities().stream().toList(), request, null);
                    return true;
                }
            }
        } catch (Exception ignored) {
            // Fall through to signed gateway header check
        }
        return false;
    }

    private boolean tryPlatformTokenProvider(String jwt, HttpServletRequest request) {
        if (jwtTokenProvider == null) {
            return false;
        }
        try {
            if (!jwtTokenProvider.validateToken(jwt)) {
                return false;
            }
            var claims = jwtTokenProvider.extractClaims(jwt);
            if ("REFRESH".equalsIgnoreCase(claims.get("typ", String.class))) {
                return false;
            }
            List<GrantedAuthority> authorities = jwtTokenProvider.getRolesFromToken(jwt).stream()
                    .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                    .toList();
            UserDetails principal = new User(claims.getSubject(), "", authorities);
            String subjectUuid = "access".equals(claims.get("typ", String.class))
                    ? claims.get("uuid", String.class) : null;
            setAuthentication(principal, authorities, request, subjectUuid);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void tryAuthenticateSignedGatewayHeaders(HttpServletRequest request) {
        String gatewaySub = request.getHeader("X-Oenexa-Sub");
        String gatewayUserId = request.getHeader("X-User-Id");
        String gatewayRoles = request.getHeader("X-User-Roles");
        String timestamp = request.getHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP);
        String signature = request.getHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE);

        boolean valid = GatewayTrustVerifier.verifyIdentityHeaders(
                gatewaySub, gatewayUserId, gatewayRoles, timestamp, signature,
                gatewayTrustSecret, System.currentTimeMillis());
        if (!valid) {
            return;
        }
        String principalName = (gatewaySub != null && !gatewaySub.isBlank()) ? gatewaySub : gatewayUserId;
        List<GrantedAuthority> authorities = (gatewayRoles != null && !gatewayRoles.isBlank())
                ? Arrays.stream(gatewayRoles.split(","))
                        .map(String::trim)
                        .filter(r -> !r.isBlank())
                        .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                        .toList()
                : List.of(new SimpleGrantedAuthority("ROLE_USER"));
        UserDetails ssoPrincipal = new User(principalName, "", authorities);
        setAuthentication(ssoPrincipal, authorities, request, gatewaySub);
    }

    private static void setAuthentication(
            UserDetails principal,
            java.util.Collection<? extends GrantedAuthority> authorities,
            HttpServletRequest request,
            String subjectUuid
    ) {
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        authToken.setDetails(subjectUuid != null && SUBJECT_UUID.matcher(subjectUuid).matches()
                ? new WalletAuthenticationDetails(request, subjectUuid)
                : new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authToken);
    }
}
