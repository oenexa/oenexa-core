package org.oenexa.wallet.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        final String authHeader = request.getHeader("Authorization");
        final String gatewaySub = request.getHeader("X-Oenexa-Sub");
        final String gatewayUserId = request.getHeader("X-User-Id");
        final String gatewayRoles = request.getHeader("X-User-Roles");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                String jwt = authHeader.substring(7);
                String userEmail = jwtUtil.extractUsername(jwt);

                if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UserDetails userDetails = this.userDetailsService.loadUserByUsername(userEmail);

                    if (jwtUtil.validateToken(jwt, userDetails)) {
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    }
                }
            } catch (Exception ignored) {
                // Gateway-signed RS256 tokens may not parse with legacy local JwtUtil or exist in wallet_db.users
            }
        }

        if (SecurityContextHolder.getContext().getAuthentication() == null
                && ((gatewaySub != null && !gatewaySub.isBlank()) || (gatewayUserId != null && !gatewayUserId.isBlank()))) {
            String principalName = (gatewaySub != null && !gatewaySub.isBlank()) ? gatewaySub : gatewayUserId;
            List<SimpleGrantedAuthority> authorities = (gatewayRoles != null && !gatewayRoles.isBlank())
                    ? Arrays.stream(gatewayRoles.split(","))
                            .map(String::trim)
                            .filter(r -> !r.isBlank())
                            .map(SimpleGrantedAuthority::new)
                            .toList()
                    : List.of(new SimpleGrantedAuthority("ROLE_USER"));

            UserDetails ssoPrincipal = new User(principalName, "", authorities);
            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                    ssoPrincipal,
                    null,
                    authorities
            );
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        filterChain.doFilter(request, response);
    }
}
