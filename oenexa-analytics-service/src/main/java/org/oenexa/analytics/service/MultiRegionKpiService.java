package org.oenexa.analytics.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Aggregates real-time multi-region latency and business volume KPIs
 * across active-active clusters (us-east-1, eu-central-1, ap-southeast-1).
 */
@Service
public class MultiRegionKpiService {

    public record RegionKpiSnapshot(
            String region,
            long requestCount,
            BigDecimal avgLatencyMs,
            long maxLatencyMs,
            BigDecimal totalVolumeUsd
    ) {}

    private static final class RegionAccumulator {
        long requestCount;
        long totalLatencyMs;
        long maxLatencyMs;
        BigDecimal totalVolumeUsd = BigDecimal.ZERO;
    }

    private final Map<String, RegionAccumulator> regionStats = new ConcurrentHashMap<>();

    public void recordMetric(String region, long latencyMs, BigDecimal volumeUsd) {
        if (region == null || region.isBlank()) {
            throw new IllegalArgumentException("region is required");
        }
        if (latencyMs < 0) {
            throw new IllegalArgumentException("latencyMs must not be negative");
        }
        BigDecimal vol = volumeUsd != null ? volumeUsd : BigDecimal.ZERO;
        if (vol.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("volumeUsd must not be negative");
        }
        String key = region.trim().toLowerCase();
        RegionAccumulator acc = regionStats.computeIfAbsent(key, k -> new RegionAccumulator());
        synchronized (acc) {
            acc.requestCount++;
            acc.totalLatencyMs += latencyMs;
            if (latencyMs > acc.maxLatencyMs) {
                acc.maxLatencyMs = latencyMs;
            }
            acc.totalVolumeUsd = acc.totalVolumeUsd.add(vol);
        }
    }

    public List<RegionKpiSnapshot> getAllRegionSnapshots() {
        return regionStats.entrySet().stream()
                .map(e -> {
                    RegionAccumulator acc = e.getValue();
                    synchronized (acc) {
                        BigDecimal avg = BigDecimal.valueOf(acc.totalLatencyMs)
                                .divide(BigDecimal.valueOf(acc.requestCount), 2, RoundingMode.HALF_UP);
                        return new RegionKpiSnapshot(
                                e.getKey(),
                                acc.requestCount,
                                avg,
                                acc.maxLatencyMs,
                                acc.totalVolumeUsd.setScale(2, RoundingMode.HALF_UP)
                        );
                    }
                })
                .sorted(Comparator.comparing(RegionKpiSnapshot::region))
                .toList();
    }
}
