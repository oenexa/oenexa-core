package org.oenexa.monitoring.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.MonitoredChainResponse;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.oenexa.monitoring.entity.ChainType;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.entity.MonitoredChainEntity;
import org.oenexa.monitoring.exception.UnsupportedChainException;
import org.oenexa.monitoring.repository.BlockchainDepositRepository;
import org.oenexa.monitoring.repository.MonitoredChainRepository;
import org.oenexa.monitoring.scanner.BlockchainNodeScanner;
import org.oenexa.monitoring.scanner.BlockchainScannerRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlockchainMonitoringServiceImpl implements BlockchainMonitoringService {

    private final MonitoredChainRepository chainRepository;
    private final BlockchainDepositRepository depositRepository;
    private final BlockchainScannerRegistry scannerRegistry;
    private final DepositProcessingService depositService;

    @PostConstruct
    public void init() {
        initDefaultChainsIfEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MonitoredChainResponse> getMonitoredChains() {
        return chainRepository.findAll().stream()
                .map(this::mapToChainResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public MonitoredChainResponse getChain(String blockchain) {
        return chainRepository.findByBlockchainIgnoreCase(blockchain)
                .map(this::mapToChainResponse)
                .orElseThrow(() -> new UnsupportedChainException("Blockchain not monitored: " + blockchain));
    }

    @Override
    @Transactional
    public void updateLastScannedBlock(String blockchain, Long blockNumber) {
        MonitoredChainEntity chain = chainRepository.findByBlockchainIgnoreCase(blockchain)
                .orElseThrow(() -> new UnsupportedChainException("Blockchain not found: " + blockchain));
        chain.setLastScannedBlock(blockNumber);
        chainRepository.save(chain);
    }

    @Override
    @Transactional
    public List<DetectedTransactionDto> scanBlock(String blockchain, Long blockNumber) {
        MonitoredChainEntity chain = chainRepository.findByBlockchainIgnoreCase(blockchain)
                .orElseThrow(() -> new UnsupportedChainException("Unsupported blockchain: " + blockchain));

        BlockchainNodeScanner scanner = scannerRegistry.getScanner(blockchain)
                .orElseThrow(() -> new UnsupportedChainException("No active scanner registered for: " + blockchain));

        List<DetectedTransactionDto> txs = scanner.scanBlock(blockchain, chain.getRpcUrl(), blockNumber);

        // Process any matching user deposits
        for (DetectedTransactionDto tx : txs) {
            depositService.processDetectedTransaction(tx);
        }

        updateLastScannedBlock(blockchain, blockNumber);
        return txs;
    }

    @Override
    @Transactional
    public void scanLatestBlocksForAllChains() {
        List<MonitoredChainEntity> activeChains = chainRepository.findByIsActiveTrue();
        for (MonitoredChainEntity chain : activeChains) {
            try {
                BlockchainNodeScanner scanner = scannerRegistry.getScanner(chain.getBlockchain()).orElse(null);
                if (scanner != null) {
                    Long latest = scanner.getLatestBlockNumber(chain.getRpcUrl());
                    if (latest != null && latest > chain.getLastScannedBlock()) {
                        long nextBlock = chain.getLastScannedBlock() > 0 ? chain.getLastScannedBlock() + 1 : latest;
                        scanBlock(chain.getBlockchain(), nextBlock);
                    }
                }
            } catch (Exception e) {
                log.debug("Failed scanning chain {}: {}", chain.getBlockchain(), e.getMessage());
            }
        }
    }

    @Override
    @Transactional
    public void checkPendingDepositsConfirmations() {
        List<BlockchainDepositEntity> pending = depositRepository.findByStatus(DepositStatus.PENDING);
        for (BlockchainDepositEntity deposit : pending) {
            try {
                MonitoredChainEntity chain = chainRepository.findByBlockchainIgnoreCase(deposit.getBlockchain()).orElse(null);
                if (chain != null) {
                    BlockchainNodeScanner scanner = scannerRegistry.getScanner(deposit.getBlockchain()).orElse(null);
                    if (scanner != null) {
                        Long latest = scanner.getLatestBlockNumber(chain.getRpcUrl());
                        if (latest != null) {
                            depositService.updateDepositConfirmations(deposit.getTxHash(), latest);
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("Confirmation check failed for deposit {}: {}", deposit.getDepositId(), e.getMessage());
            }
        }
    }

    @Transactional
    public void initDefaultChainsIfEmpty() {
        if (chainRepository.count() > 0) return;

        log.info("Initializing monitored blockchain nodes with confirmation thresholds...");
        List<MonitoredChainEntity> defaults = List.of(
                MonitoredChainEntity.builder().blockchain("OENEXA").chainType(ChainType.OENEXA_PQC).networkName("Oenexa L1 Mainnet").confirmationThreshold(1).rpcUrl("http://127.0.0.1:8545").build(),
                MonitoredChainEntity.builder().blockchain("BITCOIN").chainType(ChainType.UTXO).networkName("Bitcoin Mainnet").confirmationThreshold(2).rpcUrl("https://rpc.ankr.com/btc").build(),
                MonitoredChainEntity.builder().blockchain("ETHEREUM").chainType(ChainType.EVM).networkName("Ethereum Mainnet").confirmationThreshold(12).rpcUrl("https://rpc.ankr.com/eth").build(),
                MonitoredChainEntity.builder().blockchain("BSC").chainType(ChainType.EVM).networkName("BNB Smart Chain").confirmationThreshold(15).rpcUrl("https://rpc.ankr.com/bsc").build(),
                MonitoredChainEntity.builder().blockchain("TRON").chainType(ChainType.TRON).networkName("TRON Mainnet").confirmationThreshold(12).rpcUrl("https://api.trongrid.io").build(),
                MonitoredChainEntity.builder().blockchain("SOLANA").chainType(ChainType.SOLANA).networkName("Solana Mainnet").confirmationThreshold(32).rpcUrl("https://api.mainnet-beta.solana.com").build(),
                MonitoredChainEntity.builder().blockchain("POLYGON").chainType(ChainType.EVM).networkName("Polygon PoS").confirmationThreshold(128).rpcUrl("https://rpc.ankr.com/polygon").build(),
                MonitoredChainEntity.builder().blockchain("ARBITRUM").chainType(ChainType.EVM).networkName("Arbitrum One").confirmationThreshold(20).rpcUrl("https://rpc.ankr.com/arbitrum").build(),
                MonitoredChainEntity.builder().blockchain("OPTIMISM").chainType(ChainType.EVM).networkName("Optimism Mainnet").confirmationThreshold(20).rpcUrl("https://rpc.ankr.com/optimism").build(),
                MonitoredChainEntity.builder().blockchain("RIPPLE").chainType(ChainType.XRP_LEDGER).networkName("XRP Ledger").confirmationThreshold(1).rpcUrl("https://s1.ripple.com:51234").build(),
                MonitoredChainEntity.builder().blockchain("CARDANO").chainType(ChainType.UTXO).networkName("Cardano Mainnet").confirmationThreshold(15).rpcUrl("https://cardano-mainnet.blockfrost.io/api/v0").build(),
                MonitoredChainEntity.builder().blockchain("AVALANCHE").chainType(ChainType.EVM).networkName("Avalanche C-Chain").confirmationThreshold(12).rpcUrl("https://rpc.ankr.com/avalanche").build(),
                MonitoredChainEntity.builder().blockchain("POLKADOT").chainType(ChainType.SUBSTRATE).networkName("Polkadot Relay Chain").confirmationThreshold(2).rpcUrl("https://rpc.polkadot.io").build(),
                MonitoredChainEntity.builder().blockchain("COSMOS").chainType(ChainType.COSMOS).networkName("Cosmos Hub").confirmationThreshold(1).rpcUrl("https://cosmos-rpc.polkachu.com").build()
        );
        chainRepository.saveAll(defaults);
    }

    private MonitoredChainResponse mapToChainResponse(MonitoredChainEntity c) {
        return MonitoredChainResponse.builder()
                .id(c.getId())
                .blockchain(c.getBlockchain())
                .chainType(c.getChainType())
                .networkName(c.getNetworkName())
                .rpcUrl(c.getRpcUrl())
                .lastScannedBlock(c.getLastScannedBlock())
                .confirmationThreshold(c.getConfirmationThreshold())
                .isActive(c.getIsActive())
                .scanIntervalMs(c.getScanIntervalMs())
                .updatedAt(c.getUpdatedAt())
                .build();
    }
}
