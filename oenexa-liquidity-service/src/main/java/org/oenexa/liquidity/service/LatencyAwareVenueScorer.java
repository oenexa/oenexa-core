package org.oenexa.liquidity.service;

import org.oenexa.liquidity.dto.LiquidityVenueDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Latency-aware Smart Order Routing (SOR) venue scorer for {@code oenexa-liquidity-service}.
 * Ranks online liquidity venues using dynamic weights for observed EWMA latency, reliability score,
 * and taker fee rate.
 */
@Service
public class LatencyAwareVenueScorer {

    public record RankedVenueScore(
            String exchangeId,
            String exchangeName,
            double effectiveLatencyMs,
            BigDecimal reliabilityScore,
            BigDecimal takerFeeRate,
            BigDecimal compositeScore
    ) {}

    private final LiquidityVenueRegistry venueRegistry;
    private final double latencyWeight;
    private final double reliabilityWeight;
    private final double feeWeight;
    private final double maxAcceptableLatencyMs;
    private final double ewmaAlpha;
    private final Map<String, Double> liveLatencyMs = new ConcurrentHashMap<>();

    @Autowired
    public LatencyAwareVenueScorer(
            LiquidityVenueRegistry venueRegistry,
            @Value("${oenexa.liquidity.sor.latency-weight:0.45}") double latencyWeight,
            @Value("${oenexa.liquidity.sor.reliability-weight:0.35}") double reliabilityWeight,
            @Value("${oenexa.liquidity.sor.fee-weight:0.20}") double feeWeight,
            @Value("${oenexa.liquidity.sor.max-latency-ms:200.0}") double maxAcceptableLatencyMs,
            @Value("${oenexa.liquidity.sor.ewma-alpha:0.30}") double ewmaAlpha
    ) {
        this.venueRegistry = venueRegistry;
        this.latencyWeight = latencyWeight;
        this.reliabilityWeight = reliabilityWeight;
        this.feeWeight = feeWeight;
        this.maxAcceptableLatencyMs = maxAcceptableLatencyMs;
        this.ewmaAlpha = ewmaAlpha;
    }

    /**
     * Records a live round-trip latency sample (ms) for a venue using an Exponentially Weighted Moving Average.
     */
    public double recordLatencySample(String exchangeId, double observedLatencyMs) {
        if (exchangeId == null || exchangeId.isBlank() || observedLatencyMs < 0) {
            throw new IllegalArgumentException("Valid exchangeId and non-negative observedLatencyMs are required");
        }
        String key = exchangeId.trim().toUpperCase();
        return liveLatencyMs.compute(key, (k, prev) ->
                prev == null ? observedLatencyMs : (ewmaAlpha * observedLatencyMs) + ((1.0 - ewmaAlpha) * prev));
    }

    /**
     * Computes composite SOR scores for all ONLINE venues, sorted descending by composite score.
     */
    public List<RankedVenueScore> rankOnlineVenues() {
        return venueRegistry.getAllVenues().stream()
                .filter(v -> "ONLINE".equalsIgnoreCase(v.status()))
                .map(this::scoreVenue)
                .sorted(Comparator.comparing(RankedVenueScore::compositeScore).reversed())
                .toList();
    }

    private RankedVenueScore scoreVenue(LiquidityVenueDto venue) {
        double latency = liveLatencyMs.getOrDefault(
                venue.exchangeId().toUpperCase(),
                venue.latencyMs() != null ? venue.latencyMs().doubleValue() : maxAcceptableLatencyMs);
        double latencyNorm = Math.max(0.0, 1.0 - (latency / maxAcceptableLatencyMs));
        double reliabilityNorm = venue.reliabilityScore() != null ? venue.reliabilityScore().doubleValue() : 0.0;
        double feeNorm = Math.max(0.0, 1.0 - ((venue.takerFeeRate() != null ? venue.takerFeeRate().doubleValue() : 0.01) * 100.0));

        double rawScore = (latencyWeight * latencyNorm)
                + (reliabilityWeight * reliabilityNorm)
                + (feeWeight * feeNorm);
        BigDecimal composite = BigDecimal.valueOf(rawScore).setScale(4, RoundingMode.HALF_UP);

        return new RankedVenueScore(
                venue.exchangeId(),
                venue.exchangeName(),
                Math.round(latency * 100.0) / 100.0,
                venue.reliabilityScore(),
                venue.takerFeeRate(),
                composite
        );
    }
}
