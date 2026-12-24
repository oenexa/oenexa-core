package org.oenexa.liquidity.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LatencyAwareVenueScorer: EWMA Latency-Aware Smart Order Routing")
class LatencyAwareVenueScorerTest {

    @Test
    @DisplayName("Given default venue registry, when ranking online venues, then lowest-latency low-fee venues rank highest")
    void givenDefaultVenues_whenRanking_thenLowestLatencyLowFeeRanksFirst() {
        LatencyAwareVenueScorer scorer = new LatencyAwareVenueScorer(
                new LiquidityVenueRegistry(), 0.45, 0.35, 0.20, 200.0, 0.30);

        List<LatencyAwareVenueScorer.RankedVenueScore> ranked = scorer.rankOnlineVenues();

        assertEquals(7, ranked.size());
        assertEquals("BINANCE", ranked.get(0).exchangeId());
        assertTrue(ranked.get(0).compositeScore().compareTo(ranked.get(ranked.size() - 1).compositeScore()) > 0);
    }

    @Test
    @DisplayName("Given degraded live latency samples on BINANCE, when re-ranking, then faster venue overtakes BINANCE")
    void givenHighLatencyOnBinance_whenReRanking_thenFasterVenueOvertakes() {
        LatencyAwareVenueScorer scorer = new LatencyAwareVenueScorer(
                new LiquidityVenueRegistry(), 0.45, 0.35, 0.20, 200.0, 0.50);

        double first = scorer.recordLatencySample("BINANCE", 190.0);
        double second = scorer.recordLatencySample("BINANCE", 190.0);
        assertEquals(190.0, first, 0.01);
        assertEquals(190.0, second, 0.01);

        List<LatencyAwareVenueScorer.RankedVenueScore> ranked = scorer.rankOnlineVenues();
        assertNotEquals("BINANCE", ranked.get(0).exchangeId());
    }

    @Test
    @DisplayName("Given invalid exchangeId or negative latency, when recording sample, then IllegalArgumentException is thrown")
    void givenInvalidSample_whenRecording_thenThrowsIllegalArgumentException() {
        LatencyAwareVenueScorer scorer = new LatencyAwareVenueScorer(
                new LiquidityVenueRegistry(), 0.45, 0.35, 0.20, 200.0, 0.30);

        assertThrows(IllegalArgumentException.class, () -> scorer.recordLatencySample(null, 10.0));
        assertThrows(IllegalArgumentException.class, () -> scorer.recordLatencySample("  ", 10.0));
        assertThrows(IllegalArgumentException.class, () -> scorer.recordLatencySample("BINANCE", -1.0));
    }
}
