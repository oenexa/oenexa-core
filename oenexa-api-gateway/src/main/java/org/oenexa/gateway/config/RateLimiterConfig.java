package org.oenexa.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

import java.net.InetAddress;
import java.net.InetSocketAddress;

/**
 * Configures null-safe client IP resolution (proxy-aware via X-Forwarded-For) for gateway rate limiting.
 */
@Configuration
public class RateLimiterConfig {

    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            String forwardedFor = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                int commaIdx = forwardedFor.indexOf(',');
                String firstIp = (commaIdx > 0 ? forwardedFor.substring(0, commaIdx) : forwardedFor).trim();
                if (!firstIp.isEmpty()) {
                    return Mono.just(firstIp);
                }
            }
            InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
            if (remoteAddress != null) {
                InetAddress address = remoteAddress.getAddress();
                if (address != null) {
                    return Mono.just(address.getHostAddress());
                }
                if (remoteAddress.getHostString() != null && !remoteAddress.getHostString().isBlank()) {
                    return Mono.just(remoteAddress.getHostString());
                }
            }
            return Mono.just("unknown");
        };
    }
}
