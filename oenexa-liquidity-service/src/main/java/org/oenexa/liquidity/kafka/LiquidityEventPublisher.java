package org.oenexa.liquidity.kafka;

import org.oenexa.liquidity.dto.LiquidityExecutionResult;
import org.oenexa.liquidity.dto.RouteEstimateResponse;

public interface LiquidityEventPublisher {
    void publishOrderRouted(RouteEstimateResponse route);
    void publishOrderExecuted(LiquidityExecutionResult result);
}
