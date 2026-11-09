package org.oenexa.asset.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AssetSupplySyncScheduler {

    private final AssetDiscoveryService assetDiscoveryService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        log.info("Triggering initial Asset Discovery and Supply Sync on application ready...");
        assetDiscoveryService.runDiscoveryAndSync();
    }

    // Auto-sync every 15 minutes as per Phase Master Specification
    @Scheduled(fixedRate = 900000, initialDelay = 900000)
    public void scheduledSupplyAndMarketSync() {
        log.info("Running scheduled 15-minute Asset Supply and Market Data synchronization...");
        assetDiscoveryService.syncMarketAndSupplyMetrics();
    }
}
