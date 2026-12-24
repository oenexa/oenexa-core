package org.oenexa.exchange.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.service.ExchangeCircuitBreakerAndKillSwitchService.BreakerState;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ExchangeCircuitBreakerAndKillSwitchService: Bitget/Binance Breaker & Fail-Closed Kill-Switch")
class ExchangeCircuitBreakerAndKillSwitchServiceTest {

    @Test
    @DisplayName("Given consecutive failures on BITGET, when threshold is reached, then circuit opens fail-closed and recovers after cooldown + success")
    void givenConsecutiveFailuresOnBitget_whenThresholdReached_thenOpensAndRecovers() {
        var service = new ExchangeCircuitBreakerAndKillSwitchService(2, 30);
        Instant t0 = Instant.parse("2026-12-24T00:00:00Z");

        assertTrue(service.isTradingAllowed("BITGET", t0));

        var m1 = service.recordFailure("BITGET", "HTTP 502", t0);
        assertEquals(BreakerState.CLOSED, m1.state());
        assertTrue(service.isTradingAllowed("BITGET", t0));

        var m2 = service.recordFailure("BITGET", "HTTP 503", t0);
        assertEquals(BreakerState.OPEN, m2.state());
        assertFalse(service.isTradingAllowed("BITGET", t0.plusSeconds(10)));

        // After 30s cooldown, breaker enters HALF_OPEN and allows probe
        assertEquals(BreakerState.HALF_OPEN, service.getVenueMetrics("BITGET", t0.plusSeconds(31)).state());
        assertTrue(service.isTradingAllowed("BITGET", t0.plusSeconds(31)));

        service.recordSuccess("BITGET");
        var recovered = service.getVenueMetrics("BITGET", t0.plusSeconds(32));
        assertEquals(BreakerState.CLOSED, recovered.state());
        assertEquals(1, recovered.totalSuccesses());
        assertEquals(0, recovered.consecutiveFailures());
    }

    @Test
    @DisplayName("Given global or venue kill-switch engaged, when checking trading permission, then trading is blocked fail-closed with SHA3-256 audit logs")
    void givenKillSwitchEngaged_whenCheckingTrading_thenBlocksFailClosedAndAudits() {
        var service = new ExchangeCircuitBreakerAndKillSwitchService(5, 30);
        Instant now = Instant.now();

        var venueAudit = service.engageVenueKillSwitch("BINANCE", "ops-admin", "API key anomaly");
        assertEquals(64, venueAudit.sha3Checksum().length());
        assertFalse(service.isTradingAllowed("BINANCE", now));
        assertTrue(service.isTradingAllowed("BITGET", now));

        service.releaseVenueKillSwitch("BINANCE", "ops-admin", "Resolved");
        assertTrue(service.isTradingAllowed("BINANCE", now));

        service.engageGlobalKillSwitch("risk-officer", "Extreme volatility");
        assertFalse(service.isTradingAllowed("BINANCE", now));
        assertFalse(service.isTradingAllowed("BITGET", now));

        service.releaseGlobalKillSwitch("risk-officer", "Volatility normalized");
        assertTrue(service.isTradingAllowed("BITGET", now));
        assertEquals(4, service.getAuditLog().size());
    }
}
