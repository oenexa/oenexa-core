package org.oenexa.monitoring.scanner;

import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;

import java.util.List;

public interface BlockchainNodeScanner {
    ChainType getChainType();
    boolean supports(String blockchain);
    Long getLatestBlockNumber(String rpcUrl);
    List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber);
}
