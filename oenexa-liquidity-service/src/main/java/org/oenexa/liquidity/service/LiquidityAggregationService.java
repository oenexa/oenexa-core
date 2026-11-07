package org.oenexa.liquidity.service;

import org.oenexa.liquidity.dto.*;

import java.util.List;

public interface LiquidityAggregationService {
    List<LiquidityVenueDto> getVenues();
    LiquidityVenueDto getVenue(String exchangeId);
    ConsolidatedOrderBookDto getConsolidatedDepth(String symbol, int depth);
    RouteEstimateResponse estimateRoute(RouteEstimateRequest request);
    LiquidityExecutionResult executeRoute(ExecuteRouteRequest request);
}
