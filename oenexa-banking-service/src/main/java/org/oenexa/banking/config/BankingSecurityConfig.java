package org.oenexa.banking.config;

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
 * Stateless security configuration protecting Banking Service endpoints.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class BankingSecurityConfig {

    @Bean
    public JwtProperties bankingJwtProperties(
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
    public JwtTokenProvider bankingJwtTokenProvider(JwtProperties bankingJwtProperties) {
        return new JwtTokenProvider(bankingJwtProperties);
    }

    @Bean
    @ConditionalOnBean(HttpSecurity.class)
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtTokenProvider bankingJwtTokenProvider,
            @Value("${oenexa.gateway.trust-secret:}") String gatewayTrustSecret
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(SecurityConstants.PUBLIC_URLS).permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        new OenexaStatelessAuthFilter(bankingJwtTokenProvider, gatewayTrustSecret),
                        UsernamePasswordAuthenticationFilter.class
                );
        return http.build();
    }
}
