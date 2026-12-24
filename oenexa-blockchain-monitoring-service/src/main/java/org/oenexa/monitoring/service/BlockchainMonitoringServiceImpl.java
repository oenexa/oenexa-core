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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlockchainMonitoringServiceImpl implements BlockchainMonitoringService {

    private final MonitoredChainRepository chainRepository;
    private final BlockchainDepositRepository depositRepository;
    private final BlockchainScannerRegistry scannerRegistry;
    private final DepositProcessingService depositService;

    @Value("${oenexa.blockchain.rpc.oenexa:http://127.0.0.1:8545}")
    private String oenexaRpcUrl = "http://127.0.0.1:8545";
    @Value("${oenexa.blockchain.rpc.bitcoin:https://rpc.ankr.com/btc}")
    private String bitcoinRpcUrl = "https://rpc.ankr.com/btc";
    @Value("${oenexa.blockchain.rpc.ethereum:https://rpc.ankr.com/eth}")
    private String ethereumRpcUrl = "https://rpc.ankr.com/eth";
    @Value("${oenexa.blockchain.rpc.bsc:https://rpc.ankr.com/bsc}")
    private String bscRpcUrl = "https://rpc.ankr.com/bsc";
    @Value("${oenexa.blockchain.rpc.tron:https://api.trongrid.io}")
    private String tronRpcUrl = "https://api.trongrid.io";
    @Value("${oenexa.blockchain.rpc.solana:https://api.mainnet-beta.solana.com}")
    private String solanaRpcUrl = "https://api.mainnet-beta.solana.com";
    @Value("${oenexa.blockchain.rpc.polygon:https://rpc.ankr.com/polygon}")
    private String polygonRpcUrl = "https://rpc.ankr.com/polygon";
    @Value("${oenexa.blockchain.rpc.arbitrum:https://rpc.ankr.com/arbitrum}")
    private String arbitrumRpcUrl = "https://rpc.ankr.com/arbitrum";
    @Value("${oenexa.blockchain.rpc.optimism:https://rpc.ankr.com/optimism}")
    private String optimismRpcUrl = "https://rpc.ankr.com/optimism";
    @Value("${oenexa.blockchain.rpc.ripple:https://s1.ripple.com:51234}")
    private String rippleRpcUrl = "https://s1.ripple.com:51234";
    @Value("${oenexa.blockchain.rpc.cardano:https://cardano-mainnet.blockfrost.io/api/v0}")
    private String cardanoRpcUrl = "https://cardano-mainnet.blockfrost.io/api/v0";
    @Value("${oenexa.blockchain.rpc.avalanche:https://rpc.ankr.com/avalanche}")
    private String avalancheRpcUrl = "https://rpc.ankr.com/avalanche";
    @Value("${oenexa.blockchain.rpc.polkadot:https://rpc.polkadot.io}")
    private String polkadotRpcUrl = "https://rpc.polkadot.io";
    @Value("${oenexa.blockchain.rpc.cosmos:https://cosmos-rpc.polkachu.com}")
    private String cosmosRpcUrl = "https://cosmos-rpc.polkachu.com";

    private final Map<String, List<String>> failoverRpcUrls = new ConcurrentHashMap<>();

    public void registerFailoverRpcUrls(String blockchain, List<String> backupUrls) {
        if (blockchain == null || blockchain.isBlank() || backupUrls == null) {
            throw new IllegalArgumentException("blockchain and backupUrls are required");
        }
        List<String> sanitized = backupUrls.stream()
                .filter(u -> u != null && !u.isBlank())
                .map(String::trim)
                .toList();
        failoverRpcUrls.put(blockchain.trim().toUpperCase(), sanitized);
    }

    public List<String> resolveRpcEndpoints(MonitoredChainEntity chain) {
        List<String> endpoints = new ArrayList<>();
        if (chain != null && chain.getRpcUrl() != null && !chain.getRpcUrl().isBlank()) {
            endpoints.add(chain.getRpcUrl().trim());
        }
        if (chain != null && chain.getBlockchain() != null) {
            endpoints.addAll(failoverRpcUrls.getOrDefault(chain.getBlockchain().trim().toUpperCase(), List.of()));
        }
        return endpoints;
    }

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
                MonitoredChainEntity.builder().blockchain("OENEXA").chainType(ChainType.OENEXA_PQC).networkName("Oenexa L1 Mainnet").confirmationThreshold(1).rpcUrl(oenexaRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("BITCOIN").chainType(ChainType.UTXO).networkName("Bitcoin Mainnet").confirmationThreshold(2).rpcUrl(bitcoinRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("ETHEREUM").chainType(ChainType.EVM).networkName("Ethereum Mainnet").confirmationThreshold(12).rpcUrl(ethereumRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("BSC").chainType(ChainType.EVM).networkName("BNB Smart Chain").confirmationThreshold(15).rpcUrl(bscRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("TRON").chainType(ChainType.TRON).networkName("TRON Mainnet").confirmationThreshold(12).rpcUrl(tronRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("SOLANA").chainType(ChainType.SOLANA).networkName("Solana Mainnet").confirmationThreshold(32).rpcUrl(solanaRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("POLYGON").chainType(ChainType.EVM).networkName("Polygon PoS").confirmationThreshold(128).rpcUrl(polygonRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("ARBITRUM").chainType(ChainType.EVM).networkName("Arbitrum One").confirmationThreshold(20).rpcUrl(arbitrumRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("OPTIMISM").chainType(ChainType.EVM).networkName("Optimism Mainnet").confirmationThreshold(20).rpcUrl(optimismRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("RIPPLE").chainType(ChainType.XRP_LEDGER).networkName("XRP Ledger").confirmationThreshold(1).rpcUrl(rippleRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("CARDANO").chainType(ChainType.UTXO).networkName("Cardano Mainnet").confirmationThreshold(15).rpcUrl(cardanoRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("AVALANCHE").chainType(ChainType.EVM).networkName("Avalanche C-Chain").confirmationThreshold(12).rpcUrl(avalancheRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("POLKADOT").chainType(ChainType.SUBSTRATE).networkName("Polkadot Relay Chain").confirmationThreshold(2).rpcUrl(polkadotRpcUrl).build(),
                MonitoredChainEntity.builder().blockchain("COSMOS").chainType(ChainType.COSMOS).networkName("Cosmos Hub").confirmationThreshold(1).rpcUrl(cosmosRpcUrl).build()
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
