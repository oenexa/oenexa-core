package org.oenexa.liquidity.kafka;

import org.oenexa.liquidity.dto.LiquidityExecutionResult;
import org.oenexa.liquidity.dto.RouteEstimateResponse;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakeLiquidityEventPublisher implements LiquidityEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishOrderRouted(RouteEstimateResponse route) {
        publishedEvents.add("liquidity.order.routed:" + route.routeId());
    }

    @Override
    public void publishOrderExecuted(LiquidityExecutionResult result) {
        publishedEvents.add("liquidity.order.executed:" + result.clientOrderId());
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
