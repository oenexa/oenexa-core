package org.oenexa.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Correlates and logs edge HTTP gateway requests with distributed correlation IDs and execution latency.
 */
@Slf4j
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    @Override
    public int getOrder() {
        return -2;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startNanos = System.nanoTime();
        String existingCorrId = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID_HEADER);
        String correlationId = (existingCorrId != null && !existingCorrId.isBlank())
                ? existingCorrId.trim()
                : UUID.randomUUID().toString();

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(CORRELATION_ID_HEADER, correlationId)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
        mutatedExchange.getResponse().getHeaders().set(CORRELATION_ID_HEADER, correlationId);

        String method = mutatedRequest.getMethod().name();
        String path = mutatedRequest.getURI().getPath();

        return chain.filter(mutatedExchange).doFinally(signal -> {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            HttpStatusCode status = mutatedExchange.getResponse().getStatusCode();
            log.info("Gateway request completed: correlationId={}, method={}, path={}, status={}, durationMs={}",
                    correlationId, method, path, status != null ? status.value() : "unknown", durationMs);
        });
    }
}
