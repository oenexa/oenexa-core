package org.oenexa.asset.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.DuplicateAssetException;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.exception.NetworkNotFoundException;
import org.oenexa.asset.kafka.AssetEventPublisher;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssetServiceImpl implements AssetService {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final AssetEventPublisher eventPublisher;

    @Override
    @Transactional
    public AssetResponse createAsset(CreateAssetRequest request) {
        String symbol = request.getSymbol().trim().toUpperCase();
        if (assetRepository.existsBySymbolIgnoreCase(symbol)) {
            throw new DuplicateAssetException("Asset with symbol " + symbol + " already exists");
        }

        AssetEntity asset = AssetEntity.builder()
                .symbol(symbol)
                .name(request.getName().trim())
                .decimals(request.getDecimals())
                .iconUrl(request.getIconUrl())
                .depositStatus(AssetStatus.ENABLED)
                .withdrawalStatus(AssetStatus.ENABLED)
                .tradingStatus(AssetStatus.ENABLED)
                .minDeposit(request.getMinDeposit() != null ? request.getMinDeposit() : BigDecimal.ZERO)
                .minWithdrawal(request.getMinWithdrawal() != null ? request.getMinWithdrawal() : BigDecimal.ZERO)
                .maxWithdrawal24h(request.getMaxWithdrawal24h())
                .isBaseQuote(Boolean.TRUE.equals(request.getIsBaseQuote()))
                .build();

        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishAssetCreated(saved);
        log.info("Created new asset: {} ({})", saved.getSymbol(), saved.getName());

        return mapToAssetResponse(saved, List.of(), List.of());
    }

    @Override
    @Transactional
    public AssetNetworkResponse configureNetwork(String symbol, ConfigureNetworkRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        String blockchain = request.getBlockchain().trim().toUpperCase();

        AssetNetworkEntity network = networkRepository
                .findByAssetIdAndBlockchainIgnoreCase(asset.getId(), blockchain)
                .orElse(null);

        if (network == null) {
            network = AssetNetworkEntity.builder()
                    .assetId(asset.getId())
                    .blockchain(blockchain)
                    .networkName(request.getNetworkName().trim())
                    .contractAddress(request.getContractAddress())
                    .decimals(request.getDecimals())
                    .depositStatus(AssetStatus.ENABLED)
                    .withdrawalStatus(AssetStatus.ENABLED)
                    .minDeposit(request.getMinDeposit() != null ? request.getMinDeposit() : asset.getMinDeposit())
                    .minWithdrawal(request.getMinWithdrawal() != null ? request.getMinWithdrawal() : asset.getMinWithdrawal())
                    .withdrawalFee(request.getWithdrawalFee() != null ? request.getWithdrawalFee() : BigDecimal.ZERO)
                    .confirmationCount(request.getConfirmationCount() != null ? request.getConfirmationCount() : 12)
                    .memoRequired(Boolean.TRUE.equals(request.getMemoRequired()))
                    .gasLimit(request.getGasLimit() != null ? request.getGasLimit() : 21000L)
                    .build();
        } else {
            network.setNetworkName(request.getNetworkName().trim());
            network.setContractAddress(request.getContractAddress());
            network.setDecimals(request.getDecimals());
            if (request.getMinDeposit() != null) network.setMinDeposit(request.getMinDeposit());
            if (request.getMinWithdrawal() != null) network.setMinWithdrawal(request.getMinWithdrawal());
            if (request.getWithdrawalFee() != null) network.setWithdrawalFee(request.getWithdrawalFee());
            if (request.getConfirmationCount() != null) network.setConfirmationCount(request.getConfirmationCount());
            if (request.getMemoRequired() != null) network.setMemoRequired(request.getMemoRequired());
            if (request.getGasLimit() != null) network.setGasLimit(request.getGasLimit());
        }

        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishNetworkConfigured(saved, asset.getSymbol());
        log.info("Configured network {} for asset {}", blockchain, asset.getSymbol());

        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional
    public FeeScheduleResponse configureFees(String symbol, ConfigureFeesRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        String tier = request.getTier().trim().toUpperCase();

        FeeScheduleEntity fee = feeRepository
                .findByAssetIdAndNetworkIdAndTierIgnoreCase(asset.getId(), request.getNetworkId(), tier)
                .orElse(null);

        if (fee == null) {
            fee = FeeScheduleEntity.builder()
                    .assetId(asset.getId())
                    .networkId(request.getNetworkId())
                    .tier(tier)
                    .makerFeePercent(request.getMakerFeePercent() != null ? request.getMakerFeePercent() : BigDecimal.ZERO)
                    .takerFeePercent(request.getTakerFeePercent() != null ? request.getTakerFeePercent() : new BigDecimal("0.05"))
                    .fixedWithdrawalFee(request.getFixedWithdrawalFee() != null ? request.getFixedWithdrawalFee() : BigDecimal.ZERO)
                    .percentageWithdrawalFee(request.getPercentageWithdrawalFee() != null ? request.getPercentageWithdrawalFee() : BigDecimal.ZERO)
                    .build();
        } else {
            if (request.getMakerFeePercent() != null) fee.setMakerFeePercent(request.getMakerFeePercent());
            if (request.getTakerFeePercent() != null) fee.setTakerFeePercent(request.getTakerFeePercent());
            if (request.getFixedWithdrawalFee() != null) fee.setFixedWithdrawalFee(request.getFixedWithdrawalFee());
            if (request.getPercentageWithdrawalFee() != null) fee.setPercentageWithdrawalFee(request.getPercentageWithdrawalFee());
        }

        FeeScheduleEntity saved = feeRepository.save(fee);
        eventPublisher.publishFeesConfigured(saved, asset.getSymbol());
        log.info("Configured fee schedule for asset {} tier {}", asset.getSymbol(), tier);

        return mapToFeeResponse(saved);
    }

    @Override
    @Transactional
    public AssetResponse setDepositStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setDepositStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "DEPOSIT", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetResponse setWithdrawalStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setWithdrawalStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "WITHDRAWAL", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetResponse setTradingStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setTradingStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "TRADING", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkDepositStatus(String symbol, String blockchain, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        network.setDepositStatus(status);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "NETWORK_DEPOSIT_" + blockchain, status);
        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkWithdrawalStatus(String symbol, String blockchain, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        network.setWithdrawalStatus(status);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "NETWORK_WITHDRAWAL_" + blockchain, status);
        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getAllAssets() {
        return assetRepository.findAll().stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    return mapToAssetResponse(asset, networks, fees);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getActiveTradingAssets() {
        return assetRepository.findByTradingStatus(AssetStatus.ENABLED).stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    return mapToAssetResponse(asset, networks, fees);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
        return mapToAssetResponse(asset, networks, fees);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetNetworkResponse> getNetworksBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        return networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeeScheduleResponse> getFeeSchedulesBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        return feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public void validateDepositSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently " + asset.getDepositStatus() + " for asset " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently " + network.getDepositStatus() + " on " + blockchain + " for " + symbol);
        }

        if (amount != null && amount.compareTo(network.getMinDeposit()) < 0) {
            throw new InvalidAssetOperationException("Deposit amount " + amount + " " + symbol + " is below minimum deposit requirement of " + network.getMinDeposit());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently " + asset.getWithdrawalStatus() + " for asset " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently " + network.getWithdrawalStatus() + " on " + blockchain + " for " + symbol);
        }

        if (amount != null) {
            if (amount.compareTo(network.getMinWithdrawal()) < 0) {
                throw new InvalidAssetOperationException("Withdrawal amount " + amount + " " + symbol + " is below minimum requirement of " + network.getMinWithdrawal());
            }
            if (asset.getMaxWithdrawal24h() != null && amount.compareTo(asset.getMaxWithdrawal24h()) > 0) {
                throw new InvalidAssetOperationException("Withdrawal amount " + amount + " " + symbol + " exceeds 24-hour limit of " + asset.getMaxWithdrawal24h());
            }
        }
    }

    private AssetEntity findAssetOrThrow(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            throw new IllegalArgumentException("Asset symbol cannot be null or empty");
        }
        return assetRepository.findBySymbolIgnoreCase(symbol.trim())
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with symbol: " + symbol));
    }

    private AssetNetworkEntity findNetworkOrThrow(Long assetId, String blockchain) {
        if (blockchain == null || blockchain.trim().isEmpty()) {
            throw new IllegalArgumentException("Blockchain cannot be null or empty");
        }
        return networkRepository.findByAssetIdAndBlockchainIgnoreCase(assetId, blockchain.trim())
                .orElseThrow(() -> new NetworkNotFoundException("Network " + blockchain + " not configured for asset id: " + assetId));
    }

    private AssetResponse mapToAssetResponse(AssetEntity asset, List<AssetNetworkResponse> networks, List<FeeScheduleResponse> feeSchedules) {
        return AssetResponse.builder()
                .id(asset.getId())
                .symbol(asset.getSymbol())
                .name(asset.getName())
                .decimals(asset.getDecimals())
                .iconUrl(asset.getIconUrl())
                .depositStatus(asset.getDepositStatus())
                .withdrawalStatus(asset.getWithdrawalStatus())
                .tradingStatus(asset.getTradingStatus())
                .minDeposit(asset.getMinDeposit())
                .minWithdrawal(asset.getMinWithdrawal())
                .maxWithdrawal24h(asset.getMaxWithdrawal24h())
                .isBaseQuote(asset.getIsBaseQuote())
                .networks(networks)
                .feeSchedules(feeSchedules)
                .createdAt(asset.getCreatedAt())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }

    private AssetNetworkResponse mapToNetworkResponse(AssetNetworkEntity network) {
        return AssetNetworkResponse.builder()
                .id(network.getId())
                .assetId(network.getAssetId())
                .blockchain(network.getBlockchain())
                .networkName(network.getNetworkName())
                .contractAddress(network.getContractAddress())
                .decimals(network.getDecimals())
                .depositStatus(network.getDepositStatus())
                .withdrawalStatus(network.getWithdrawalStatus())
                .minDeposit(network.getMinDeposit())
                .minWithdrawal(network.getMinWithdrawal())
                .withdrawalFee(network.getWithdrawalFee())
                .confirmationCount(network.getConfirmationCount())
                .memoRequired(network.getMemoRequired())
                .gasLimit(network.getGasLimit())
                .createdAt(network.getCreatedAt())
                .updatedAt(network.getUpdatedAt())
                .build();
    }

    private FeeScheduleResponse mapToFeeResponse(FeeScheduleEntity fee) {
        return FeeScheduleResponse.builder()
                .id(fee.getId())
                .assetId(fee.getAssetId())
                .networkId(fee.getNetworkId())
                .tier(fee.getTier())
                .makerFeePercent(fee.getMakerFeePercent())
                .takerFeePercent(fee.getTakerFeePercent())
                .fixedWithdrawalFee(fee.getFixedWithdrawalFee())
                .percentageWithdrawalFee(fee.getPercentageWithdrawalFee())
                .updatedAt(fee.getUpdatedAt())
                .build();
    }
}
