package org.oenexa.monitoring.service;

import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.MonitoredChainResponse;

import java.util.List;

public interface BlockchainMonitoringService {
    List<MonitoredChainResponse> getMonitoredChains();
    MonitoredChainResponse getChain(String blockchain);
    void updateLastScannedBlock(String blockchain, Long blockNumber);
    List<DetectedTransactionDto> scanBlock(String blockchain, Long blockNumber);
    void scanLatestBlocksForAllChains();
    void checkPendingDepositsConfirmations();
}
