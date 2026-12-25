package org.oenexa.monitoring.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DepositTrackingResponse;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.dto.SimulateDepositRequest;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.entity.MonitoredChainEntity;
import org.oenexa.monitoring.exception.DepositNotFoundException;
import org.oenexa.monitoring.kafka.DepositEventPublisher;
import org.oenexa.monitoring.repository.BlockchainDepositRepository;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.monitoring.repository.MonitoredChainRepository;
import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DepositProcessingServiceImpl implements DepositProcessingService {

    private final MonitoredAddressRepository addressRepository;
    private final BlockchainDepositRepository depositRepository;
    private final MonitoredChainRepository chainRepository;
    private final DepositEventPublisher eventPublisher;

    @Override
    @Transactional
    public void registerAddress(RegisterMonitoredAddressRequest request) {
        requireSupportedDeposit(request.getCurrency(), request.getBlockchain(), "registration");
        String blockchain = request.getBlockchain().trim().toUpperCase();
        String address = request.getAddress().trim();

        Optional<MonitoredAddressEntity> existing = addressRepository
                .findByBlockchainIgnoreCaseAndAddressIgnoreCase(blockchain, address);

        if (existing.isPresent()) {
            MonitoredAddressEntity entity = existing.get();
            requireSupportedDeposit(entity.getCurrency(), entity.getBlockchain(), "reassignment");
            entity.setUserId(request.getUserId());
            entity.setWalletId(request.getWalletId());
            entity.setCurrency(request.getCurrency().trim().toUpperCase());
            entity.setMemoTag(request.getMemoTag());
            entity.setIsActive(true);
            addressRepository.save(entity);
            log.info("Updated existing monitored address {} on {}", address, blockchain);
        } else {
            MonitoredAddressEntity entity = MonitoredAddressEntity.builder()
                    .userId(request.getUserId())
                    .walletId(request.getWalletId())
                    .blockchain(blockchain)
                    .currency(request.getCurrency().trim().toUpperCase())
                    .address(address)
                    .memoTag(request.getMemoTag())
                    .isActive(true)
                    .build();
            addressRepository.save(entity);
            log.info("Registered new monitored address {} on {} for user {}", address, blockchain, request.getUserId());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<MonitoredAddressEntity> getUserAddresses(Long userId) {
        return addressRepository.findByUserId(userId);
    }

    @Override
    @Transactional
    public DepositTrackingResponse processDetectedTransaction(DetectedTransactionDto tx) {
        String blockchain = tx.getBlockchain().trim().toUpperCase();
        String destinationAddress = tx.getDestinationAddress().trim();

        // 1. Match destination address against known monitored addresses
        MonitoredAddressEntity monitoredAddr = addressRepository
                .findByBlockchainIgnoreCaseAndAddressIgnoreCase(blockchain, destinationAddress)
                .orElse(null);

        if (monitoredAddr == null) {
            // Not our user's address; ignore
            return null;
        }

        // 2. Check if transaction was already detected
        Optional<BlockchainDepositEntity> existing = depositRepository
                .findByTxHashIgnoreCaseAndBlockchainIgnoreCaseAndDestinationAddressIgnoreCase(
                        tx.getTxHash(), blockchain, destinationAddress);

        if (existing.isPresent()) {
            return mapToResponse(existing.get());
        }

        // 3. Resolve required confirmation threshold
        int requiredConfs = chainRepository.findByBlockchainIgnoreCase(blockchain)
                .map(MonitoredChainEntity::getConfirmationThreshold)
                .orElse(12);

        // 4. Create Deposit Entity in DETECTED state
        String depositId = "DEP-" + UUID.randomUUID().toString().substring(0, 13).toUpperCase();
        BlockchainDepositEntity deposit = BlockchainDepositEntity.builder()
                .depositId(depositId)
                .txHash(tx.getTxHash())
                .blockchain(blockchain)
                .currency(tx.getCurrency() != null ? tx.getCurrency().toUpperCase() : monitoredAddr.getCurrency())
                .amount(tx.getAmount())
                .senderAddress(tx.getSenderAddress())
                .destinationAddress(destinationAddress)
                .memoTag(tx.getMemoTag())
                .userId(monitoredAddr.getUserId())
                .walletId(monitoredAddr.getWalletId())
                .blockNumber(tx.getBlockNumber() != null ? tx.getBlockNumber() : 0L)
                .blockHash(tx.getBlockHash())
                .confirmationCount(1)
                .requiredConfirmations(requiredConfs)
                .status(DepositStatus.DETECTED)
                .build();

        BlockchainDepositEntity saved = depositRepository.save(deposit);
        log.info("Deposit DETECTED: {} of {} {} on {} for user {}",
                saved.getDepositId(), saved.getAmount(), saved.getCurrency(), blockchain, saved.getUserId());

        // Retain scanner evidence without emitting events that could authorize settlement.
        if (NativeSettlementPolicy.isHeld(saved.getCurrency(), blockchain)
                || NativeSettlementPolicy.isHeld(monitoredAddr.getCurrency(), blockchain)) {
            log.warn("event=PQC_NATIVE_DEPOSIT_HELD stage=detection depositId={}", saved.getDepositId());
            return mapToResponse(saved);
        }

        // Publish deposit.detected event
        eventPublisher.publishDepositDetected(saved);

        // Transition: Check if confirmations satisfy requirement immediately (e.g. single-confirmation chains)
        if (saved.getConfirmationCount() >= saved.getRequiredConfirmations()) {
            saved.setStatus(DepositStatus.CONFIRMED);
            saved.setConfirmedAt(Instant.now());
            saved = depositRepository.save(saved);
            log.info("Deposit CONFIRMED immediately: {} for user {}", saved.getDepositId(), saved.getUserId());
            eventPublisher.publishDepositConfirmed(saved);
        } else {
            saved.setStatus(DepositStatus.PENDING);
            saved = depositRepository.save(saved);
            log.info("Deposit PENDING confirmations ({}/{}): {}",
                    saved.getConfirmationCount(), saved.getRequiredConfirmations(), saved.getDepositId());
            eventPublisher.publishDepositPending(saved);
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public DepositTrackingResponse processSimulatedDeposit(SimulateDepositRequest request) {
        requireSupportedDeposit(request.getCurrency(), request.getBlockchain(), "simulation");
        String blockchain = request.getBlockchain().trim().toUpperCase();
        String destinationAddress = request.getDestinationAddress().trim();

        // If destination address is not registered, create a default test monitored address
        MonitoredAddressEntity monitoredAddr = addressRepository
                .findByBlockchainIgnoreCaseAndAddressIgnoreCase(blockchain, destinationAddress)
                .orElseGet(() -> {
                    MonitoredAddressEntity newAddr = MonitoredAddressEntity.builder()
                            .userId(100001L)
                            .walletId(1L)
                            .blockchain(blockchain)
                            .currency(request.getCurrency().trim().toUpperCase())
                            .address(destinationAddress)
                            .memoTag(request.getMemoTag())
                            .isActive(true)
                            .build();
                    return addressRepository.save(newAddr);
                });

        requireSupportedDeposit(monitoredAddr.getCurrency(), blockchain, "simulation_target");
        int confs = request.getConfirmationCount() != null ? request.getConfirmationCount() : 1;
        int requiredConfs = chainRepository.findByBlockchainIgnoreCase(blockchain)
                .map(MonitoredChainEntity::getConfirmationThreshold)
                .orElse(12);

        String txHash = request.getTxHash() != null && !request.getTxHash().trim().isEmpty()
                ? request.getTxHash()
                : "0x" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");

        String depositId = "DEP-SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        DepositStatus initialStatus = (confs >= requiredConfs) ? DepositStatus.CONFIRMED : DepositStatus.PENDING;

        BlockchainDepositEntity deposit = BlockchainDepositEntity.builder()
                .depositId(depositId)
                .txHash(txHash)
                .blockchain(blockchain)
                .currency(request.getCurrency().trim().toUpperCase())
                .amount(request.getAmount())
                .senderAddress(request.getSenderAddress() != null ? request.getSenderAddress() : "0xExternalSender")
                .destinationAddress(destinationAddress)
                .memoTag(request.getMemoTag())
                .userId(monitoredAddr.getUserId())
                .walletId(monitoredAddr.getWalletId())
                .blockNumber(request.getBlockNumber() != null ? request.getBlockNumber() : 1000000L)
                .confirmationCount(confs)
                .requiredConfirmations(requiredConfs)
                .status(DepositStatus.DETECTED)
                .build();

        BlockchainDepositEntity saved = depositRepository.save(deposit);
        eventPublisher.publishDepositDetected(saved);

        if (initialStatus == DepositStatus.CONFIRMED) {
            saved.setStatus(DepositStatus.CONFIRMED);
            saved.setConfirmedAt(Instant.now());
            saved = depositRepository.save(saved);
            eventPublisher.publishDepositConfirmed(saved);
        } else {
            saved.setStatus(DepositStatus.PENDING);
            saved = depositRepository.save(saved);
            eventPublisher.publishDepositPending(saved);
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public DepositTrackingResponse updateDepositConfirmations(String txHash, long currentBlockNumber) {
        BlockchainDepositEntity deposit = depositRepository.findByTxHashIgnoreCase(txHash)
                .orElseThrow(() -> new DepositNotFoundException("Deposit not found with txHash: " + txHash));

        if (deposit.getStatus() == DepositStatus.CONFIRMED || deposit.getStatus() == DepositStatus.CREDITED) {
            return mapToResponse(deposit);
        }

        // A legacy watch entry may carry the native asset even when the scanner reports a different one.
        if (NativeSettlementPolicy.isHeld(deposit.getCurrency(), deposit.getBlockchain())
                || addressRepository.findByBlockchainIgnoreCaseAndAddressIgnoreCase(
                        deposit.getBlockchain(), deposit.getDestinationAddress())
                        .map(address -> NativeSettlementPolicy.isHeld(address.getCurrency(), address.getBlockchain()))
                        .orElse(true)) {
            log.warn("event=DEPOSIT_CONFIRMATION_HELD reason=native_or_missing_watch depositId={}", deposit.getDepositId());
            return mapToResponse(deposit);
        }

        int newConfirmations = (int) Math.max(1, currentBlockNumber - deposit.getBlockNumber() + 1);
        deposit.setConfirmationCount(newConfirmations);

        if (newConfirmations >= deposit.getRequiredConfirmations()) {
            deposit.setStatus(DepositStatus.CONFIRMED);
            deposit.setConfirmedAt(Instant.now());
            deposit = depositRepository.save(deposit);
            log.info("Deposit reached confirmation threshold ({}/{}): {}",
                    newConfirmations, deposit.getRequiredConfirmations(), deposit.getDepositId());
            eventPublisher.publishDepositConfirmed(deposit);
        } else {
            deposit.setStatus(DepositStatus.PENDING);
            deposit = depositRepository.save(deposit);
            eventPublisher.publishDepositPending(deposit);
        }

        return mapToResponse(deposit);
    }

    @Override
    @Transactional(readOnly = true)
    public DepositTrackingResponse getDepositByTxHash(String txHash) {
        return depositRepository.findByTxHashIgnoreCase(txHash)
                .map(this::mapToResponse)
                .orElseThrow(() -> new DepositNotFoundException("Deposit not found with txHash: " + txHash));
    }

    @Override
    @Transactional(readOnly = true)
    public DepositTrackingResponse getDepositById(String depositId) {
        return depositRepository.findByDepositId(depositId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new DepositNotFoundException("Deposit not found with depositId: " + depositId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepositTrackingResponse> getDepositsByUser(Long userId) {
        return depositRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepositTrackingResponse> getDepositsByStatus(DepositStatus status) {
        return depositRepository.findByStatus(status).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private static void requireSupportedDeposit(String asset, String network, String stage) {
        if (NativeSettlementPolicy.isHeld(asset, network)) {
            log.warn("event=PQC_NATIVE_DEPOSIT_REJECTED stage={}", stage);
            throw new IllegalArgumentException("Native ONXC deposit settlement is unavailable");
        }
    }

    private DepositTrackingResponse mapToResponse(BlockchainDepositEntity d) {
        return DepositTrackingResponse.builder()
                .depositId(d.getDepositId())
                .txHash(d.getTxHash())
                .blockchain(d.getBlockchain())
                .currency(d.getCurrency())
                .amount(d.getAmount())
                .senderAddress(d.getSenderAddress())
                .destinationAddress(d.getDestinationAddress())
                .memoTag(d.getMemoTag())
                .userId(d.getUserId())
                .walletId(d.getWalletId())
                .blockNumber(d.getBlockNumber())
                .confirmationCount(d.getConfirmationCount())
                .requiredConfirmations(d.getRequiredConfirmations())
                .status(d.getStatus())
                .failureReason(d.getFailureReason())
                .ledgerReferenceId(d.getLedgerReferenceId())
                .detectedAt(d.getDetectedAt())
                .confirmedAt(d.getConfirmedAt())
                .creditedAt(d.getCreditedAt())
                .build();
    }
}
