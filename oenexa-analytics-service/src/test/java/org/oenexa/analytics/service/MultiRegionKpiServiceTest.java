package org.oenexa.analytics.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.analytics.service.MultiRegionKpiService.RegionKpiSnapshot;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MultiRegionKpiService BDD Test Suite")
class MultiRegionKpiServiceTest {

    @Test
    @DisplayName("Given multi-region latency and volume samples, When aggregated, Then produces accurate regional KPI snapshots")
    void givenRegionalMetrics_whenAggregated_thenReturnsAccurateSnapshots() {
        // Given
        MultiRegionKpiService service = new MultiRegionKpiService();

        // When
        service.recordMetric("us-east-1", 10L, new BigDecimal("5000.00"));
        service.recordMetric("us-east-1", 30L, new BigDecimal("15000.00"));
        service.recordMetric("us-east-1", 20L, null);
        service.recordMetric("eu-central-1", 15L, new BigDecimal("8000.00"));

        List<RegionKpiSnapshot> snapshots = service.getAllRegionSnapshots();

        // Then
        assertEquals(2, snapshots.size());
        assertEquals("eu-central-1", snapshots.get(0).region());
        RegionKpiSnapshot us = snapshots.get(1);
        assertEquals("us-east-1", us.region());
        assertEquals(3L, us.requestCount());
        assertEquals(0, new BigDecimal("20.00").compareTo(us.avgLatencyMs()));
        assertEquals(30L, us.maxLatencyMs());
        assertEquals(0, new BigDecimal("20000.00").compareTo(us.totalVolumeUsd()));

        // Validation guards
        assertThrows(IllegalArgumentException.class, () -> service.recordMetric(null, 5, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.recordMetric(" ", 5, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.recordMetric("us-east-1", -1, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.recordMetric("us-east-1", 5, new BigDecimal("-1")));
    }
}
