package org.oenexa.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("RegionMetadataFilter BDD Test Suite")
class RegionMetadataFilterTest {

    @Test
    @DisplayName("Given configured multi-region metadata, When request passes gateway filter, Then propagates region headers on request and response")
    void givenRegionConfig_whenFiltered_thenPropagatesRegionHeaders() {
        // Given
        RegionMetadataFilter filter = new RegionMetadataFilter("eu-central-1", "active-secondary");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/market/ticker").build()
        );
        final ServerWebExchange[] captured = new ServerWebExchange[1];
        GatewayFilterChain chain = ex -> {
            captured[0] = ex;
            return Mono.empty();
        };

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(-3, filter.getOrder());
        assertEquals("eu-central-1", captured[0].getRequest().getHeaders().getFirst(RegionMetadataFilter.REGION_HEADER));
        assertEquals("active-secondary", captured[0].getRequest().getHeaders().getFirst(RegionMetadataFilter.REGION_ROLE_HEADER));
        assertEquals("eu-central-1", exchange.getResponse().getHeaders().getFirst(RegionMetadataFilter.REGION_HEADER));
        assertEquals("active-secondary", exchange.getResponse().getHeaders().getFirst(RegionMetadataFilter.REGION_ROLE_HEADER));
    }
}
