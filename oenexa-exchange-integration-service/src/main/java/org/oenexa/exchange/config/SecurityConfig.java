package org.oenexa.exchange.config;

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
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless security configuration protecting exchange trading and credential administration APIs.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public JwtProperties exchangeJwtProperties(
            @Value("${oenexa.jwt.secret:${JWT_SECRET:}}") String secret,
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
    public JwtTokenProvider exchangeJwtTokenProvider(JwtProperties exchangeJwtProperties) {
        return new JwtTokenProvider(exchangeJwtProperties);
    }

    @Bean
    @ConditionalOnBean(HttpSecurity.class)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtTokenProvider exchangeJwtTokenProvider,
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
                        .requestMatchers("/actuator/health/**", "/health").permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/exchanges/status",
                                "/api/v1/exchanges/*/status",
                                "/api/v1/exchanges/*/ticker/**",
                                "/api/v1/exchanges/*/orderbook/**",
                                "/api/v1/exchanges/*/price/**",
                                "/api/v1/exchanges/*/trades/**",
                                "/api/v1/bots/status"
                        ).permitAll()
                        .requestMatchers("/api/v1/exchanges/credentials/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        new OenexaStatelessAuthFilter(exchangeJwtTokenProvider, gatewayTrustSecret),
                        UsernamePasswordAuthenticationFilter.class
                );
        return http.build();
    }
}
