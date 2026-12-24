package org.oenexa.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Propagates dynamic multi-region routing metadata headers on gateway requests and responses
 * to support active-active regional observability, canary verification, and failover auditing.
 */
@Component
public class RegionMetadataFilter implements GlobalFilter, Ordered {

    public static final String REGION_HEADER = "X-Oenexa-Region";
    public static final String REGION_ROLE_HEADER = "X-Oenexa-Region-Role";

    private final String region;
    private final String regionRole;

    public RegionMetadataFilter(
            @Value("${oenexa.region:${OENEXA_REGION:local}}") String region,
            @Value("${oenexa.region.role:${OENEXA_REGION_ROLE:primary}}") String regionRole
    ) {
        this.region = region;
        this.regionRole = regionRole;
    }

    @Override
    public int getOrder() {
        return -3;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(REGION_HEADER, region)
                .header(REGION_ROLE_HEADER, regionRole)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
        mutatedExchange.getResponse().getHeaders().set(REGION_HEADER, region);
        mutatedExchange.getResponse().getHeaders().set(REGION_ROLE_HEADER, regionRole);
        return chain.filter(mutatedExchange);
    }
}
