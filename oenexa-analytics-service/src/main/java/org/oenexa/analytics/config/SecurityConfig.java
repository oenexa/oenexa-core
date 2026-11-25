package org.oenexa.analytics.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.oenexa.security.config.SecurityConstants;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.jwt.OenexaStatelessAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless security configuration protecting analytics reporting, platform metrics, and ingest endpoints.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public JwtProperties analyticsJwtProperties(
            @Value("${oenexa.jwt.secret:${JWT_SECRET:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}}") String secret,
            @Value("${oenexa.jwt.issuer:oenexa}") String issuer,
            @Value("${oenexa.jwt.public-key-pem:}") String publicKeyPem
    ) {
        JwtProperties props = new JwtProperties();
        props.setSecret(secret);
        props.setIssuer(issuer);
        if (publicKeyPem != null && !publicKeyPem.isBlank()) {
            props.setAsymmetricEnabled(true);
            props.setPublicKeyPem(publicKeyPem);
        }
        return props;
    }

    @Bean
    public JwtTokenProvider analyticsJwtTokenProvider(JwtProperties analyticsJwtProperties) {
        return new JwtTokenProvider(analyticsJwtProperties);
    }

    @Bean
    @ConditionalOnBean(HttpSecurity.class)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtTokenProvider analyticsJwtTokenProvider,
            @Value("${oenexa.gateway.trust-secret:}") String gatewayTrustSecret
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authException) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"success\":false,\"message\":\"Unauthorized\"}");
                        })
                        .accessDeniedHandler((req, res, accessDeniedException) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"success\":false,\"message\":\"Forbidden\"}");
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
                        .requestMatchers(SecurityConstants.PUBLIC_URLS).permitAll()
                        .requestMatchers("/actuator/health/**", "/health", "/actuator/info").permitAll()
                        .requestMatchers("/api/v1/analytics/ingest/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/analytics/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        new OenexaStatelessAuthFilter(analyticsJwtTokenProvider, gatewayTrustSecret),
                        UsernamePasswordAuthenticationFilter.class
                );
        return http.build();
    }
}
