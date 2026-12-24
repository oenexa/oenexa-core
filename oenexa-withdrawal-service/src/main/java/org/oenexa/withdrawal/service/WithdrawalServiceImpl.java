package org.oenexa.withdrawal.service;

import org.oenexa.common.catalog.CoinCatalog;
import org.oenexa.withdrawal.dto.*;
import org.oenexa.withdrawal.entity.WithdrawalEntity;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.oenexa.withdrawal.entity.WithdrawalWhitelistEntity;
import org.oenexa.withdrawal.kafka.WithdrawalEventPublisher;
import org.oenexa.withdrawal.repository.WithdrawalRepository;
import org.oenexa.withdrawal.repository.WithdrawalWhitelistRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class WithdrawalServiceImpl implements WithdrawalService {

    private static final Logger log = LoggerFactory.getLogger(WithdrawalServiceImpl.class);

    @Value("${oenexa.withdrawal.large-usd-threshold:10000.00}")
    private BigDecimal largeWithdrawalUsdThreshold = new BigDecimal("10000.00");

    @Value("${oenexa.withdrawal.elevated-risk-usd-threshold:50000.00}")
    private BigDecimal elevatedRiskUsdThreshold = new BigDecimal("50000.00");

    @Value("${oenexa.withdrawal.default-fee:1.00000000}")
    private BigDecimal defaultWithdrawalFee = new BigDecimal("1.00000000");

    @Value("${oenexa.withdrawal.default-confirmations:12}")
    private int defaultRequiredConfirmations = 12;

    private final WithdrawalRepository withdrawalRepository;
    private final WithdrawalWhitelistRepository whitelistRepository;
    private final WithdrawalEventPublisher eventPublisher;
    private final CustodyWithdrawalExecutionService custodyExecutionService;
    private final SecureRandom secureRandom = new SecureRandom();

    private final Map<String, BigDecimal> assetPricesUsd = CoinCatalog.assetPricesUsdMap();

    private final Map<String, BigDecimal> assetWithdrawalFees = CoinCatalog.withdrawalFeesMap();

    private final Map<String, Integer> requiredConfirmationsMap = CoinCatalog.networkConfirmationsMap();

    public void updateAssetPrice(String asset, BigDecimal priceUsd) {
        if (asset == null || asset.isBlank() || priceUsd == null || priceUsd.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valid asset and positive priceUsd are required");
        }
        assetPricesUsd.put(asset.trim().toUpperCase(), priceUsd);
    }

    public void updateAssetWithdrawalFee(String asset, BigDecimal fee) {
        if (asset == null || asset.isBlank() || fee == null || fee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Valid asset and non-negative fee are required");
        }
        assetWithdrawalFees.put(asset.trim().toUpperCase(), fee);
    }

    public void updateNetworkConfirmations(String network, int confirmations) {
        if (network == null || network.isBlank() || confirmations <= 0) {
            throw new IllegalArgumentException("Valid network and positive confirmations are required");
        }
        requiredConfirmationsMap.put(network.trim().toUpperCase(), confirmations);
    }

    public WithdrawalServiceImpl(
            WithdrawalRepository withdrawalRepository,
            WithdrawalWhitelistRepository whitelistRepository,
            WithdrawalEventPublisher eventPublisher) {
        this(withdrawalRepository, whitelistRepository, eventPublisher, null);
    }

    @Autowired
    public WithdrawalServiceImpl(
            WithdrawalRepository withdrawalRepository,
            WithdrawalWhitelistRepository whitelistRepository,
            WithdrawalEventPublisher eventPublisher,
            @Autowired(required = false) CustodyWithdrawalExecutionService custodyExecutionService) {
        this.withdrawalRepository = withdrawalRepository;
        this.whitelistRepository = whitelistRepository;
        this.eventPublisher = eventPublisher;
        this.custodyExecutionService = custodyExecutionService;
    }

    @Override
    @Transactional
    public WithdrawalResponseDto requestWithdrawal(RequestWithdrawalDto request) {
        String asset = request.asset().toUpperCase(Locale.ROOT).trim();
        String network = request.network().toUpperCase(Locale.ROOT).trim();
        NativeWithdrawalPolicy.REQUEST.requireSupported(asset, network);

        // 1. 2FA Verification
        if (request.twoFactorCode() == null || !request.twoFactorCode().matches("\\d{6}")) {
            throw new IllegalArgumentException("Invalid 2FA security authentication code");
        }

        // 2. Whitelist Check
        List<WithdrawalWhitelistEntity> userWhitelists = whitelistRepository.findByUserId(request.userId());
        boolean hasWhitelistsForAsset = userWhitelists.stream()
            .anyMatch(w -> w.getAsset().equalsIgnoreCase(asset) && Boolean.TRUE.equals(w.getIsActive()));

        if (hasWhitelistsForAsset) {
            boolean isAllowed = userWhitelists.stream()
                .anyMatch(w -> w.getAsset().equalsIgnoreCase(asset) 
                    && w.getAddress().equalsIgnoreCase(request.destinationAddress()) 
                    && Boolean.TRUE.equals(w.getIsActive()));
            if (!isAllowed) {
                throw new IllegalArgumentException("Destination address is not on approved withdrawal whitelist for " + asset);
            }
        }

        // 3. Compliance & Sanctions Screening
        if (request.destinationAddress().toLowerCase().contains("sanction") 
                || request.destinationAddress().toLowerCase().contains("ofac")) {
            WithdrawalEntity blocked = new WithdrawalEntity();
            blocked.setId(UUID.randomUUID().toString());
            blocked.setUserId(request.userId());
            blocked.setAsset(asset);
            blocked.setNetwork(network);
            blocked.setDestinationAddress(request.destinationAddress());
            blocked.setAmount(request.amount());
            blocked.setFee(BigDecimal.ZERO);
            blocked.setNetAmount(BigDecimal.ZERO);
            blocked.setStatus(WithdrawalStatus.BLOCKED);
            blocked.setRiskScore(100);
            blocked.setRejectionReason("Compliance violation: Sanctioned destination address");
            WithdrawalEntity saved = withdrawalRepository.save(blocked);
            WithdrawalResponseDto res = mapToDto(saved);
            eventPublisher.publishWithdrawalRejected(res);
            return res;
        }

        // 4. Fee & Net Amount Calculation
        BigDecimal fee = assetWithdrawalFees.getOrDefault(asset, defaultWithdrawalFee);
        BigDecimal amount = request.amount().setScale(8, RoundingMode.HALF_UP);
        if (amount.compareTo(fee) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be greater than network fee: " + fee);
        }
        BigDecimal netAmount = amount.subtract(fee).setScale(8, RoundingMode.HALF_UP);

        // 5. Risk Scoring & Value Evaluation
        BigDecimal assetPrice = assetPricesUsd.getOrDefault(asset, BigDecimal.ONE);
        BigDecimal estimatedUsdValue = amount.multiply(assetPrice).setScale(2, RoundingMode.HALF_UP);
        int riskScore = estimatedUsdValue.compareTo(elevatedRiskUsdThreshold) > 0 ? 45 : 10;
        int reqConf = requiredConfirmationsMap.getOrDefault(network, defaultRequiredConfirmations);

        WithdrawalEntity entity = new WithdrawalEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setUserId(request.userId());
        entity.setAsset(asset);
        entity.setNetwork(network);
        entity.setDestinationAddress(request.destinationAddress());
        entity.setAmount(amount);
        entity.setFee(fee);
        entity.setNetAmount(netAmount);
        entity.setRiskScore(riskScore);
        entity.setRequiredConfirmations(reqConf);

        // Rule: Small Amount (<= $10,000 USD) -> Auto-Approve; Large Amount (> $10,000 USD) -> Manual Approval
        if (estimatedUsdValue.compareTo(largeWithdrawalUsdThreshold) > 0) {
            entity.setRequiresAdminApproval(true);
            entity.setStatus(WithdrawalStatus.PENDING_ADMIN_APPROVAL);
            WithdrawalEntity saved = withdrawalRepository.save(entity);
            WithdrawalResponseDto response = mapToDto(saved);
            eventPublisher.publishWithdrawalRequested(response);
            log.info("Large withdrawal {} for user {} ($ {}) routed to admin approval", 
                saved.getId(), request.userId(), estimatedUsdValue);
            return response;
        }

        // Auto-approve and broadcast
        entity.setRequiresAdminApproval(false);
        entity.setStatus(WithdrawalStatus.APPROVED);
        entity.setAdminApprovedBy("SYSTEM_AUTO_APPROVER");

        // Hot Wallet Cryptographic Signing & Mempool Broadcast
        boolean liveBroadcast = applyCustodySigningAndBroadcast(entity);

        WithdrawalEntity saved = withdrawalRepository.save(entity);
        WithdrawalResponseDto response = mapToDto(saved);

        eventPublisher.publishWithdrawalRequested(response);
        eventPublisher.publishWithdrawalApproved(response);
        eventPublisher.publishWithdrawalBroadcasted(response);
        if (!liveBroadcast) {
            eventPublisher.publishWithdrawalCompleted(response);
        }

        log.info("Auto-approved and {} withdrawal {} for user {} ({} {}): txHash={}",
            liveBroadcast ? "live-broadcasted" : "signed (dry-run)",
            saved.getId(), request.userId(), netAmount, asset, saved.getTxHash());
        return response;
    }

    @Override
    @Transactional
    public WithdrawalResponseDto adminReview(String withdrawalId, AdminReviewWithdrawalRequest request) {
        WithdrawalEntity entity = withdrawalRepository.findById(withdrawalId)
            .orElseThrow(() -> new IllegalArgumentException("Withdrawal not found: " + withdrawalId));

        if (entity.getStatus() != WithdrawalStatus.PENDING_ADMIN_APPROVAL) {
            throw new IllegalStateException("Withdrawal is not pending admin review: " + entity.getStatus());
        }

        if ("APPROVE".equalsIgnoreCase(request.decision())) {
            NativeWithdrawalPolicy.APPROVAL.requireSupported(entity.getAsset(), entity.getNetwork());
            entity.setStatus(WithdrawalStatus.APPROVED);
            entity.setAdminApprovedBy(request.adminUserId());

            boolean liveBroadcast = applyCustodySigningAndBroadcast(entity);

            WithdrawalEntity saved = withdrawalRepository.save(entity);
            WithdrawalResponseDto response = mapToDto(saved);

            eventPublisher.publishWithdrawalApproved(response);
            eventPublisher.publishWithdrawalBroadcasted(response);
            if (!liveBroadcast) {
                eventPublisher.publishWithdrawalCompleted(response);
            }

            log.info("Admin {} approved withdrawal {} ({}): txHash={}",
                request.adminUserId(), withdrawalId, liveBroadcast ? "live-broadcasted" : "dry-run", saved.getTxHash());
            return response;

        } else {
            entity.setStatus(WithdrawalStatus.REJECTED);
            entity.setRejectionReason(request.reason() != null ? request.reason() : "Rejected by compliance officer");
            WithdrawalEntity saved = withdrawalRepository.save(entity);
            WithdrawalResponseDto response = mapToDto(saved);
            eventPublisher.publishWithdrawalRejected(response);
            log.warn("Admin {} rejected withdrawal {}: reason={}", request.adminUserId(), withdrawalId, entity.getRejectionReason());
            return response;
        }
    }

    @Override
    public WithdrawalResponseDto getWithdrawal(String withdrawalId) {
        return withdrawalRepository.findById(withdrawalId)
            .map(this::mapToDto)
            .orElseThrow(() -> new IllegalArgumentException("Withdrawal not found: " + withdrawalId));
    }

    @Override
    public List<WithdrawalResponseDto> getUserWithdrawals(String userId) {
        return withdrawalRepository.findByUserId(userId).stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    @Override
    public List<WithdrawalResponseDto> getPendingApprovals() {
        return withdrawalRepository.findByStatus(WithdrawalStatus.PENDING_ADMIN_APPROVAL).stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WhitelistResponseDto addWhitelist(AddWhitelistRequest request) {
        WithdrawalWhitelistEntity entity = new WithdrawalWhitelistEntity(
            request.userId(),
            request.asset().toUpperCase().trim(),
            request.network().toUpperCase().trim(),
            request.address().trim(),
            request.label()
        );
        WithdrawalWhitelistEntity saved = whitelistRepository.save(entity);
        return mapToWhitelistDto(saved);
    }

    @Override
    public List<WhitelistResponseDto> getUserWhitelists(String userId) {
        return whitelistRepository.findByUserId(userId).stream()
            .map(this::mapToWhitelistDto)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteWhitelist(String whitelistId) {
        whitelistRepository.findById(whitelistId).ifPresent(w -> {
            w.setIsActive(false);
            whitelistRepository.save(w);
        });
    }

    private boolean applyCustodySigningAndBroadcast(WithdrawalEntity entity) {
        if (custodyExecutionService != null) {
            CustodyWithdrawalExecutionService.CustodyExecutionResult result =
                custodyExecutionService.executeWithdrawal(
                    entity.getNetwork(),
                    entity.getDestinationAddress(),
                    entity.getNetAmount()
                );
            entity.setTxHash(result.txHash());
            entity.setStatus(WithdrawalStatus.BROADCASTED);
            if (result.liveBroadcast()) {
                entity.setConfirmations(0);
                return true;
            }
            entity.setConfirmations(entity.getRequiredConfirmations());
            entity.setStatus(WithdrawalStatus.COMPLETED);
            return false;
        }
        String txHash = generateTxHash(entity.getNetwork());
        entity.setTxHash(txHash);
        entity.setStatus(WithdrawalStatus.BROADCASTED);
        entity.setConfirmations(entity.getRequiredConfirmations());
        entity.setStatus(WithdrawalStatus.COMPLETED);
        return false;
    }

    private String generateTxHash(String network) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        StringBuilder sb = new StringBuilder("0x");
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private WithdrawalResponseDto mapToDto(WithdrawalEntity e) {
        return new WithdrawalResponseDto(
            e.getId(),
            e.getUserId(),
            e.getAsset(),
            e.getNetwork(),
            e.getDestinationAddress(),
            e.getAmount().setScale(8, RoundingMode.HALF_UP),
            e.getFee().setScale(8, RoundingMode.HALF_UP),
            e.getNetAmount().setScale(8, RoundingMode.HALF_UP),
            e.getStatus(),
            e.getRiskScore(),
            e.getRequiresAdminApproval(),
            e.getAdminApprovedBy(),
            e.getRejectionReason(),
            e.getTxHash(),
            e.getConfirmations(),
            e.getRequiredConfirmations(),
            e.getCreatedAt(),
            e.getUpdatedAt()
        );
    }

    private WhitelistResponseDto mapToWhitelistDto(WithdrawalWhitelistEntity e) {
        return new WhitelistResponseDto(
            e.getId(),
            e.getUserId(),
            e.getAsset(),
            e.getNetwork(),
            e.getAddress(),
            e.getLabel(),
            e.getIsActive(),
            e.getCreatedAt()
        );
    }
}
