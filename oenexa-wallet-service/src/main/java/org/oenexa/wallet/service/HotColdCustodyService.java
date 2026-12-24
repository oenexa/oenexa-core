package org.oenexa.wallet.service;

import jakarta.annotation.PostConstruct;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.CustodySweepEntity;
import org.oenexa.wallet.entity.CustodySweepEntity.SweepStatus;
import org.oenexa.wallet.entity.CustodyVaultEntity;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultSecurityType;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultStatus;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultType;
import org.oenexa.wallet.kafka.WalletEventPublisher;
import org.oenexa.wallet.repository.CustodySweepRepository;
import org.oenexa.wallet.repository.CustodyVaultRepository;
import org.oenexa.wallet.util.CryptoAddressGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class HotColdCustodyService {

    private static final Logger log = LoggerFactory.getLogger(HotColdCustodyService.class);

    @Value("${oenexa.custody.target-cold-ratio:0.9500}")
    private BigDecimal targetColdRatio = new BigDecimal("0.9500");

    @Value("${oenexa.custody.target-hot-ratio:0.0500}")
    private BigDecimal targetHotRatio = new BigDecimal("0.0500");

    @Value("${oenexa.custody.rebalance-tolerance:0.0100}")
    private BigDecimal rebalanceTolerance = new BigDecimal("0.0100");

    private final CustodyVaultRepository custodyVaultRepository;
    private final CustodySweepRepository custodySweepRepository;
    private final WalletEventPublisher walletEventPublisher;

    public HotColdCustodyService(CustodyVaultRepository custodyVaultRepository,
                                 CustodySweepRepository custodySweepRepository,
                                 @Autowired(required = false) WalletEventPublisher walletEventPublisher) {
        this.custodyVaultRepository = custodyVaultRepository;
        this.custodySweepRepository = custodySweepRepository;
        this.walletEventPublisher = walletEventPublisher;
    }

    @PostConstruct
    @Transactional
    public void initDefaultVaultsIfEmpty() {
        if (custodyVaultRepository.count() > 0) {
            return;
        }
        log.info("Initializing institutional Cold (95%) and Hot (5%) vaults for all 15 premier assets");
        LocalDateTime now = LocalDateTime.now();

        List<CustodyVaultEntity> defaultVaults = List.of(
                // BTC
                createVault(VaultType.COLD, "BTC", "Bitcoin", "bc1qcoldvaultbtc95950000000000000000000001", null, new BigDecimal("950.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "BTC", "Bitcoin", "bc1qhotvaultbtc050500000000000000000000001", null, new BigDecimal("50.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // ETH
                createVault(VaultType.COLD, "ETH", "Ethereum", "0x1111111254fb6c44bac0bed2854e76f90643097d", null, new BigDecimal("9500.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "ETH", "Ethereum", "0x71C8fb8613330f89Fb6222b10D0b1274F56E7801", null, new BigDecimal("500.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // USDT
                createVault(VaultType.COLD, "USDT", "Tron", "TScoldvaulttrc20usdt00000000000001", null, new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "USDT", "Tron", "TY7hotvaulttrc20usdt00000000000001", null, new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),
                createVault(VaultType.COLD, "USDT", "Ethereum", "0x33333330d0b1274f56e780133333333333333333", null, new BigDecimal("4750000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "USDT", "Ethereum", "0x22222220d0b1274f56e780122222222222222222", null, new BigDecimal("250000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // USDC
                createVault(VaultType.COLD, "USDC", "Ethereum", "0x55555550d0b1274f56e780155555555555555555", null, new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "USDC", "Ethereum", "0x44444440d0b1274f56e780144444444444444444", null, new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // BNB
                createVault(VaultType.COLD, "BNB", "BNB Chain", "0x77777770d0b1274f56e780177777777777777777", null, new BigDecimal("95000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "BNB", "BNB Chain", "0x66666660d0b1274f56e780166666666666666666", null, new BigDecimal("5000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // SOL
                createVault(VaultType.COLD, "SOL", "Solana", "ColdVaultSoL11111111111111111111111111111111", null, new BigDecimal("95000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "SOL", "Solana", "HotVaultSoL1111111111111111111111111111111111", null, new BigDecimal("5000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // TRX
                createVault(VaultType.COLD, "TRX", "Tron", "TColdVaultTrx11111111111111111111111", null, new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "TRX", "Tron", "THotVaultTrx111111111111111111111111", null, new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // XRP
                createVault(VaultType.COLD, "XRP", "Ripple", "rColdVaultXrp1111111111111111111111", "999999", new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "XRP", "Ripple", "rHotVaultXrp1111111111111111111111", "100001", new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // MATIC
                createVault(VaultType.COLD, "MATIC", "Polygon", "0x99999990d0b1274f56e780199999999999999999", null, new BigDecimal("950000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "MATIC", "Polygon", "0x88888880d0b1274f56e780188888888888888888", null, new BigDecimal("50000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // DOGE
                createVault(VaultType.COLD, "DOGE", "Dogecoin", "DColdVaultDoge1111111111111111111111", null, new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "DOGE", "Dogecoin", "DHotVaultDoge11111111111111111111111", null, new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // ADA
                createVault(VaultType.COLD, "ADA", "Cardano", "addr1qcoldvaultada1111111111111111111111111111111111111111111", null, new BigDecimal("9500000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "ADA", "Cardano", "addr1qhotvaultada1111111111111111111111111111111111111111111", null, new BigDecimal("500000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // AVAX
                createVault(VaultType.COLD, "AVAX", "Avalanche", "0xbbbbbbb0d0b1274f56e7801bbbbbbbbbbbbbbbbb", null, new BigDecimal("95000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "AVAX", "Avalanche", "0xaaaaaaa0d0b1274f56e7801aaaaaaaaaaaaaaaaa", null, new BigDecimal("5000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // DOT
                createVault(VaultType.COLD, "DOT", "Polkadot", "1ColdVaultDot11111111111111111111111111111111", null, new BigDecimal("950000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "DOT", "Polkadot", "1HotVaultDot1111111111111111111111111111111111", null, new BigDecimal("50000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // LINK
                createVault(VaultType.COLD, "LINK", "Ethereum", "0xddddddd0d0b1274f56e7801ddddddddddddddddd", null, new BigDecimal("950000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "LINK", "Ethereum", "0xccccccc0d0b1274f56e7801ccccccccccccccccc", null, new BigDecimal("50000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now),

                // ATOM
                createVault(VaultType.COLD, "ATOM", "Cosmos", "cosmos1coldvaultatom111111111111111111111111", "888888", new BigDecimal("950000.000000000000000000"), targetColdRatio, VaultSecurityType.HARDWARE_HSM, now),
                createVault(VaultType.HOT,  "ATOM", "Cosmos", "cosmos1hotvaultatom1111111111111111111111111", "100002", new BigDecimal("50000.000000000000000000"),  targetHotRatio,  VaultSecurityType.MPC_2OF3, now)
        );

        custodyVaultRepository.saveAll(defaultVaults);
        log.info("Initialized {} institutional custody vaults successfully", defaultVaults.size());
    }

    private CustodyVaultEntity createVault(VaultType type, String curr, String chain, String addr, String tag, BigDecimal bal, BigDecimal ratio, VaultSecurityType sec, LocalDateTime now) {
        return CustodyVaultEntity.builder()
                .vaultType(type)
                .currency(curr)
                .blockchain(chain)
                .address(addr)
                .addressTag(tag)
                .balance(bal)
                .targetRatio(ratio)
                .securityType(sec)
                .status(VaultStatus.ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    @Transactional(readOnly = true)
    public List<CustodyVaultResponse> getAllVaults() {
        return custodyVaultRepository.findAll().stream()
                .map(this::toVaultResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CustodyVaultResponse> getVaultsByCurrency(String currency) {
        return custodyVaultRepository.findByCurrency(currency.trim().toUpperCase()).stream()
                .map(this::toVaultResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CustodySweepResponse> getSweeps(String currency) {
        List<CustodySweepEntity> list = (currency != null && !currency.isBlank())
                ? custodySweepRepository.findByCurrency(currency.trim().toUpperCase())
                : custodySweepRepository.findAll();
        return list.stream().map(this::toSweepResponse).toList();
    }

    @Transactional
    public CustodySweepResponse executeSweep(CustodySweepRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Sweep amount must be strictly greater than zero");
        }
        String curr = request.currency().trim().toUpperCase(Locale.ROOT);
        String chain = request.blockchain().trim();
        WalletSettlementPolicy.CUSTODY_SWEEP.requireSupportedNetwork(curr, chain);

        // A declared legacy destination cannot authorize a debit from a native source vault.
        var sourceVault = custodyVaultRepository.findByAddress(request.sourceAddress());
        sourceVault.ifPresent(source -> WalletSettlementPolicy.CUSTODY_SWEEP.requireSupportedNetwork(
                source.getCurrency(), source.getBlockchain()));

        // Locate destination vault
        VaultType destType = VaultType.valueOf(request.destinationType().toUpperCase());
        CustodyVaultEntity destVault = custodyVaultRepository.findByVaultTypeAndCurrencyAndBlockchain(destType, curr, chain)
                .orElseThrow(() -> new ResourceNotFoundException("CustodyVault", "type+curr+chain", destType + ":" + curr + ":" + chain));
        WalletSettlementPolicy.CUSTODY_SWEEP.requireSupportedNetwork(destVault.getCurrency(), destVault.getBlockchain());
        log.info("event=CUSTODY_SWEEP_STARTED destinationType={} destinationVaultId={}", destType, destVault.getId());

        LocalDateTime now = LocalDateTime.now();
        String sweepUuid = UUID.randomUUID().toString();
        String txHash = CryptoAddressGenerator.generateTxHash("0x");
        BigDecimal fee = BigDecimal.ZERO; // Internal custody network sweep fee

        CustodySweepEntity sweep = CustodySweepEntity.builder()
                .sweepUuid(sweepUuid)
                .sourceAddress(request.sourceAddress())
                .sourceType(request.sourceType())
                .destinationAddress(destVault.getAddress())
                .destinationType(destType.name())
                .currency(curr)
                .blockchain(chain)
                .amount(request.amount())
                .networkFee(fee)
                .txHash(txHash)
                .status(SweepStatus.CONFIRMED)
                .createdAt(now)
                .completedAt(now)
                .build();

        CustodySweepEntity savedSweep = custodySweepRepository.save(sweep);

        // Update destination vault balance
        destVault.setBalance(destVault.getBalance().add(request.amount()));
        destVault.setLastSweepAt(now);
        destVault.setUpdatedAt(now);
        custodyVaultRepository.save(destVault);

        // If source is also a vault, deduct balance
        sourceVault.ifPresent(srcVault -> {
            if (srcVault.getBalance().compareTo(request.amount()) >= 0) {
                srcVault.setBalance(srcVault.getBalance().subtract(request.amount()));
                srcVault.setUpdatedAt(now);
                custodyVaultRepository.save(srcVault);
            }
        });

        // Publish events
        publishEvent(EventTopics.CUSTODY_SWEEP_COMPLETED, sweepUuid, Map.of(
                "sweepUuid", sweepUuid,
                "currency", curr,
                "blockchain", chain,
                "amount", request.amount(),
                "destinationVault", destType.name(),
                "txHash", txHash
        ));

        return toSweepResponse(savedSweep);
    }

    @Transactional
    public RebalanceCustodyResponse rebalanceCustody(String currency) {
        String curr = currency != null ? currency.trim().toUpperCase() : "USDT";
        log.info("Initiating institutional 95/5 Hot/Cold rebalancing analysis for currency={}", curr);

        List<CustodyVaultEntity> vaults = custodyVaultRepository.findByCurrency(curr);
        CustodyVaultEntity coldVault = vaults.stream()
                .filter(v -> v.getVaultType() == VaultType.COLD)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Cold Vault not configured for currency " + curr));

        CustodyVaultEntity hotVault = vaults.stream()
                .filter(v -> v.getVaultType() == VaultType.HOT)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Hot Vault not configured for currency " + curr));

        BigDecimal coldBal = coldVault.getBalance();
        BigDecimal hotBal = hotVault.getBalance();
        BigDecimal total = coldBal.add(hotBal);

        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return RebalanceCustodyResponse.builder()
                    .currency(curr)
                    .totalColdBalance(BigDecimal.ZERO)
                    .totalHotBalance(BigDecimal.ZERO)
                    .totalVaultBalance(BigDecimal.ZERO)
                    .coldRatio(targetColdRatio)
                    .hotRatio(targetHotRatio)
                    .rebalanceRequired(false)
                    .actionTaken("Total balance zero - no rebalancing required")
                    .sweepsTriggered(List.of())
                    .build();
        }

        BigDecimal currentHotRatio = hotBal.divide(total, 4, RoundingMode.HALF_UP);
        BigDecimal currentColdRatio = coldBal.divide(total, 4, RoundingMode.HALF_UP);

        BigDecimal hotDeviation = currentHotRatio.subtract(targetHotRatio).abs();
        boolean needsRebalance = hotDeviation.compareTo(rebalanceTolerance) > 0;

        List<CustodySweepResponse> triggeredSweeps = new ArrayList<>();
        String actionTaken = "Vaults in balance (95% Cold / 5% Hot compliant)";

        if (needsRebalance) {
            BigDecimal targetHotBal = total.multiply(targetHotRatio).setScale(8, RoundingMode.HALF_UP);
            if (hotBal.compareTo(targetHotBal) > 0) {
                // Hot wallet has excess liquidity -> sweep excess to Cold Vault (air-gapped storage)
                BigDecimal excess = hotBal.subtract(targetHotBal);
                CustodySweepResponse sweep = executeSweep(CustodySweepRequest.builder()
                        .sourceAddress(hotVault.getAddress())
                        .sourceType("HOT_WALLET")
                        .destinationType("COLD")
                        .currency(curr)
                        .blockchain(hotVault.getBlockchain())
                        .amount(excess)
                        .build());
                triggeredSweeps.add(sweep);
                actionTaken = "Swept excess liquidity of " + excess + " " + curr + " from Hot Vault to Cold Storage";
            } else {
                // Hot wallet below 5% reserve -> replenish Hot Vault from Cold Vault
                BigDecimal deficit = targetHotBal.subtract(hotBal);
                CustodySweepResponse sweep = executeSweep(CustodySweepRequest.builder()
                        .sourceAddress(coldVault.getAddress())
                        .sourceType("COLD_VAULT")
                        .destinationType("HOT")
                        .currency(curr)
                        .blockchain(coldVault.getBlockchain())
                        .amount(deficit)
                        .build());
                triggeredSweeps.add(sweep);
                actionTaken = "Replenished Hot Vault with " + deficit + " " + curr + " from Cold Storage to maintain 5% liquid reserve";
            }

            publishEvent(EventTopics.CUSTODY_REBALANCED, curr, Map.of(
                    "currency", curr,
                    "previousColdRatio", currentColdRatio,
                    "previousHotRatio", currentHotRatio,
                    "targetColdRatio", targetColdRatio,
                    "targetHotRatio", targetHotRatio,
                    "actionTaken", actionTaken
            ));
        }

        return RebalanceCustodyResponse.builder()
                .currency(curr)
                .totalColdBalance(coldVault.getBalance())
                .totalHotBalance(hotVault.getBalance())
                .totalVaultBalance(coldVault.getBalance().add(hotVault.getBalance()))
                .coldRatio(coldVault.getBalance().divide(coldVault.getBalance().add(hotVault.getBalance()), 4, RoundingMode.HALF_UP))
                .hotRatio(hotVault.getBalance().divide(coldVault.getBalance().add(hotVault.getBalance()), 4, RoundingMode.HALF_UP))
                .rebalanceRequired(needsRebalance)
                .actionTaken(actionTaken)
                .sweepsTriggered(triggeredSweeps)
                .build();
    }

    private CustodyVaultResponse toVaultResponse(CustodyVaultEntity v) {
        return CustodyVaultResponse.builder()
                .id(v.getId())
                .vaultType(v.getVaultType().name())
                .currency(v.getCurrency())
                .blockchain(v.getBlockchain())
                .address(v.getAddress())
                .addressTag(v.getAddressTag())
                .balance(v.getBalance())
                .targetRatio(v.getTargetRatio())
                .securityType(v.getSecurityType().name())
                .status(v.getStatus().name())
                .lastSweepAt(v.getLastSweepAt())
                .build();
    }

    private CustodySweepResponse toSweepResponse(CustodySweepEntity s) {
        return CustodySweepResponse.builder()
                .sweepUuid(s.getSweepUuid())
                .sourceAddress(s.getSourceAddress())
                .sourceType(s.getSourceType())
                .destinationAddress(s.getDestinationAddress())
                .destinationType(s.getDestinationType())
                .currency(s.getCurrency())
                .blockchain(s.getBlockchain())
                .amount(s.getAmount())
                .networkFee(s.getNetworkFee())
                .txHash(s.getTxHash())
                .status(s.getStatus().name())
                .createdAt(s.getCreatedAt())
                .completedAt(s.getCompletedAt())
                .build();
    }

    private void publishEvent(String eventType, String key, Object payload) {
        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    eventType,
                    PlatformEvent.create("oenexa-wallet-service", key,
                            UUID.randomUUID().toString(), eventType, payload)
            );
        }
    }
}
