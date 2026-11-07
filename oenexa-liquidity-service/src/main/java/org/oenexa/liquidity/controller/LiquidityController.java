package org.oenexa.liquidity.controller;

import jakarta.validation.Valid;
import org.oenexa.liquidity.dto.*;
import org.oenexa.liquidity.service.LiquidityAggregationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/liquidity")
public class LiquidityController {

    private final LiquidityAggregationService liquidityService;

    public LiquidityController(LiquidityAggregationService liquidityService) {
        this.liquidityService = liquidityService;
    }

    @GetMapping("/venues")
    public ResponseEntity<List<LiquidityVenueDto>> getVenues() {
        return ResponseEntity.ok(liquidityService.getVenues());
    }

    @GetMapping("/venues/{exchangeId}")
    public ResponseEntity<LiquidityVenueDto> getVenue(@PathVariable String exchangeId) {
        return ResponseEntity.ok(liquidityService.getVenue(exchangeId));
    }

    @GetMapping("/depth/consolidated/{symbol}")
    public ResponseEntity<ConsolidatedOrderBookDto> getConsolidatedDepth(
            @PathVariable String symbol,
            @RequestParam(defaultValue = "20") int depth) {
        return ResponseEntity.ok(liquidityService.getConsolidatedDepth(symbol, depth));
    }

    @PostMapping("/route/estimate")
    public ResponseEntity<RouteEstimateResponse> estimateRoute(
            @Valid @RequestBody RouteEstimateRequest request) {
        return ResponseEntity.ok(liquidityService.estimateRoute(request));
    }

    @PostMapping("/route/execute")
    public ResponseEntity<LiquidityExecutionResult> executeRoute(
            @Valid @RequestBody ExecuteRouteRequest request) {
        return ResponseEntity.ok(liquidityService.executeRoute(request));
    }
}
