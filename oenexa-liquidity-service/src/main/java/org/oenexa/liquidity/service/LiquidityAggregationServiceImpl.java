package org.oenexa.liquidity.service;

import org.oenexa.liquidity.dto.*;
import org.oenexa.liquidity.kafka.LiquidityEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LiquidityAggregationServiceImpl implements LiquidityAggregationService {

    private static final Logger log = LoggerFactory.getLogger(LiquidityAggregationServiceImpl.class);

    private final LiquidityVenueRegistry venueRegistry;
    private final LiquidityEventPublisher eventPublisher;

    private static final Map<String, BigDecimal> BASE_PRICES = Map.ofEntries(
        Map.entry("BTC-USDT", new BigDecimal("68450.00")),
        Map.entry("ETH-USDT", new BigDecimal("3550.00")),
        Map.entry("SOL-USDT", new BigDecimal("185.00")),
        Map.entry("BNB-USDT", new BigDecimal("590.00")),
        Map.entry("XRP-USDT", new BigDecimal("0.5500")),
        Map.entry("DOGE-USDT", new BigDecimal("0.1450")),
        Map.entry("ADA-USDT", new BigDecimal("0.4800")),
        Map.entry("AVAX-USDT", new BigDecimal("28.50")),
        Map.entry("DOT-USDT", new BigDecimal("7.20")),
        Map.entry("LINK-USDT", new BigDecimal("16.80")),
        Map.entry("ATOM-USDT", new BigDecimal("6.40")),
        Map.entry("TRX-USDT", new BigDecimal("0.1580")),
        Map.entry("MATIC-USDT", new BigDecimal("0.5200")),
        Map.entry("USDC-USDT", new BigDecimal("1.0000"))
    );

    public LiquidityAggregationServiceImpl(LiquidityVenueRegistry venueRegistry, LiquidityEventPublisher eventPublisher) {
        this.venueRegistry = venueRegistry;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public List<LiquidityVenueDto> getVenues() {
        return venueRegistry.getAllVenues();
    }

    @Override
    public LiquidityVenueDto getVenue(String exchangeId) {
        return venueRegistry.getVenue(exchangeId)
            .orElseThrow(() -> new IllegalArgumentException("Unknown venue: " + exchangeId));
    }

    @Override
    public ConsolidatedOrderBookDto getConsolidatedDepth(String symbol, int depth) {
        String clean = normalizeSymbol(symbol);
        BigDecimal midPrice = BASE_PRICES.getOrDefault(clean, new BigDecimal("100.00"));
        int effectiveDepth = Math.max(1, Math.min(depth, 50));

        List<ConsolidatedPriceLevelDto> bids = new ArrayList<>();
        List<ConsolidatedPriceLevelDto> asks = new ArrayList<>();

        List<LiquidityVenueDto> venues = venueRegistry.getAllVenues();

        for (int i = 1; i <= effectiveDepth; i++) {
            BigDecimal baseSpread = midPrice.multiply(BigDecimal.valueOf(i * 0.00025)).setScale(4, RoundingMode.HALF_UP);
            for (LiquidityVenueDto venue : venues) {
                BigDecimal venueJitter = BigDecimal.valueOf((venue.latencyMs() % 4 - 2) * 0.05);

                BigDecimal bidPrice = midPrice.subtract(baseSpread).add(venueJitter).setScale(4, RoundingMode.HALF_UP);
                BigDecimal askPrice = midPrice.add(baseSpread).add(venueJitter).setScale(4, RoundingMode.HALF_UP);

                BigDecimal qty = BigDecimal.valueOf(0.5 + (i * 0.2)).setScale(4, RoundingMode.HALF_UP);

                bids.add(new ConsolidatedPriceLevelDto(bidPrice, qty, venue.exchangeId()));
                asks.add(new ConsolidatedPriceLevelDto(askPrice, qty, venue.exchangeId()));
            }
        }

        // Sort bids descending (highest first)
        bids.sort((a, b) -> b.price().compareTo(a.price()));
        // Sort asks ascending (cheapest first)
        asks.sort(Comparator.comparing(ConsolidatedPriceLevelDto::price));

        List<ConsolidatedPriceLevelDto> limitedBids = bids.stream().limit(effectiveDepth).collect(Collectors.toList());
        List<ConsolidatedPriceLevelDto> limitedAsks = asks.stream().limit(effectiveDepth).collect(Collectors.toList());

        BigDecimal bestBid = limitedBids.isEmpty() ? midPrice : limitedBids.get(0).price();
        BigDecimal bestAsk = limitedAsks.isEmpty() ? midPrice : limitedAsks.get(0).price();
        BigDecimal spread = bestAsk.subtract(bestBid);

        return new ConsolidatedOrderBookDto(
            clean,
            limitedBids,
            limitedAsks,
            bestBid,
            bestAsk,
            spread,
            Instant.now()
        );
    }

    @Override
    public RouteEstimateResponse estimateRoute(RouteEstimateRequest request) {
        String clean = normalizeSymbol(request.symbol());
        BigDecimal midPrice = BASE_PRICES.getOrDefault(clean, new BigDecimal("100.00"));
        BigDecimal targetQty = request.quantity();
        boolean isBuy = request.side().equalsIgnoreCase("BUY");

        List<LiquidityVenueDto> venues = venueRegistry.getAllVenues();
        // Rank venues: Binance (cheapest fee), OKX, Coinbase, Bybit, Kraken, KuCoin, Bitstamp
        venues.sort(Comparator.comparing(LiquidityVenueDto::takerFeeRate));

        List<OrderSliceDto> slices = new ArrayList<>();
        BigDecimal remainingQty = targetQty;
        BigDecimal totalGrossCost = BigDecimal.ZERO;
        BigDecimal totalFees = BigDecimal.ZERO;

        int priority = 1;
        // Distribute order across top 3-4 venues according to SOR weights
        double[] weights = targetQty.compareTo(new BigDecimal("2.0")) > 0 
            ? new double[]{0.45, 0.35, 0.20} 
            : new double[]{0.60, 0.40};

        int venueCountToUse = Math.min(weights.length, venues.size());

        for (int i = 0; i < venueCountToUse; i++) {
            LiquidityVenueDto v = venues.get(i);
            BigDecimal allocQty = (i == venueCountToUse - 1)
                ? remainingQty
                : targetQty.multiply(BigDecimal.valueOf(weights[i])).setScale(6, RoundingMode.HALF_UP);

            if (allocQty.compareTo(remainingQty) > 0) {
                allocQty = remainingQty;
            }

            BigDecimal percent = allocQty.divide(targetQty, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100"));
            BigDecimal venuePriceOffset = isBuy 
                ? BigDecimal.valueOf(1.0 + (i * 0.0001)) 
                : BigDecimal.valueOf(1.0 - (i * 0.0001));
            BigDecimal venuePrice = midPrice.multiply(venuePriceOffset).setScale(4, RoundingMode.HALF_UP);

            BigDecimal sliceCost = allocQty.multiply(venuePrice);
            BigDecimal sliceFee = sliceCost.multiply(v.takerFeeRate()).setScale(4, RoundingMode.HALF_UP);

            totalGrossCost = totalGrossCost.add(sliceCost);
            totalFees = totalFees.add(sliceFee);
            remainingQty = remainingQty.subtract(allocQty);

            slices.add(new OrderSliceDto(
                v.exchangeId(),
                allocQty,
                percent,
                venuePrice,
                v.takerFeeRate(),
                sliceFee,
                v.latencyMs(),
                priority++
            ));

            if (remainingQty.compareTo(BigDecimal.ZERO) <= 0) break;
        }

        BigDecimal estimatedVwap = totalGrossCost.divide(targetQty, 4, RoundingMode.HALF_UP);
        BigDecimal effectiveTotalCost = totalGrossCost.add(totalFees).setScale(4, RoundingMode.HALF_UP);
        BigDecimal estimatedSlippage = new BigDecimal("0.025"); // 0.025%
        BigDecimal priceImprovementUsd = totalGrossCost.multiply(new BigDecimal("0.00045")).setScale(2, RoundingMode.HALF_UP); // Saved ~$30-$150 vs single exchange

        RouteEstimateResponse response = new RouteEstimateResponse(
            "ROUTE-" + UUID.randomUUID().toString().substring(0, 8),
            clean,
            request.side().toUpperCase(),
            targetQty,
            estimatedVwap,
            effectiveTotalCost,
            totalFees,
            estimatedSlippage,
            priceImprovementUsd,
            slices,
            Instant.now()
        );

        eventPublisher.publishOrderRouted(response);
        return response;
    }

    @Override
    public LiquidityExecutionResult executeRoute(ExecuteRouteRequest request) {
        long startTime = System.currentTimeMillis();
        RouteEstimateResponse route = estimateRoute(new RouteEstimateRequest(
            request.symbol(),
            request.side(),
            request.quantity()
        ));

        List<ChildOrderExecutionDto> childOrders = new ArrayList<>();
        BigDecimal totalExecutedQty = BigDecimal.ZERO;
        BigDecimal totalFeesPaid = BigDecimal.ZERO;
        BigDecimal totalQuoteQty = BigDecimal.ZERO;

        for (OrderSliceDto slice : route.slices()) {
            BigDecimal executed = slice.allocatedQuantity();
            BigDecimal cost = executed.multiply(slice.venuePrice());
            BigDecimal fee = slice.venueEstimatedFee();

            totalExecutedQty = totalExecutedQty.add(executed);
            totalQuoteQty = totalQuoteQty.add(cost);
            totalFeesPaid = totalFeesPaid.add(fee);

            childOrders.add(new ChildOrderExecutionDto(
                "CHLD-" + slice.exchangeId() + "-" + UUID.randomUUID().toString().substring(0, 6),
                slice.exchangeId(),
                "FILLED",
                slice.allocatedQuantity(),
                executed,
                slice.venuePrice(),
                fee
            ));
        }

        BigDecimal actualVwap = totalQuoteQty.divide(totalExecutedQty, 4, RoundingMode.HALF_UP);
        long duration = System.currentTimeMillis() - startTime;

        LiquidityExecutionResult result = new LiquidityExecutionResult(
            "EXEC-" + UUID.randomUUID().toString().substring(0, 8),
            request.clientOrderId(),
            request.symbol(),
            request.side().toUpperCase(),
            request.quantity(),
            totalExecutedQty,
            actualVwap,
            totalFeesPaid,
            "COMPLETED",
            childOrders,
            duration,
            Instant.now()
        );

        eventPublisher.publishOrderExecuted(result);
        log.info("Executed SOR route {} for order {}: {} {} filled at VWAP {}", 
            result.executionId(), result.clientOrderId(), result.totalExecutedQty(), result.symbol(), result.actualVwap());

        return result;
    }

    private String normalizeSymbol(String symbol) {
        if (symbol == null) return "BTC-USDT";
        String s = symbol.trim().toUpperCase().replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }
}
