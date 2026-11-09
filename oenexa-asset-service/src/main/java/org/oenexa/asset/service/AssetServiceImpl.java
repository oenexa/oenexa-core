package org.oenexa.asset.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.*;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.DuplicateAssetException;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.exception.NetworkNotFoundException;
import org.oenexa.asset.kafka.AssetEventPublisher;
import org.oenexa.asset.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssetServiceImpl implements AssetService {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final AssetEventPublisher eventPublisher;
    private final CoinMarketDataService marketDataService;

    private final BlockchainNetworkRepository blockchainNetworkRepository;
    private final AssetContractRepository contractRepository;
    private final AssetSupplyRepository supplyRepository;
    private final AssetMarketStatsRepository marketStatsRepository;
    private final AssetExchangeListingRepository listingRepository;
    private final AssetWalletSupportRepository walletSupportRepository;
    private final AssetDiscoveryService discoveryService;

    @PostConstruct
    public void init() {
        if (assetRepository.count() == 0) {
            log.info("Asset repository is empty. Initializing default 15 premier cryptocurrency assets...");
            seedDefaultAssetsIfEmpty();
        }
    }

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
                .slug(request.getName().trim().toLowerCase().replace(" ", "-"))
                .decimals(request.getDecimals())
                .iconUrl(request.getIconUrl())
                .websiteUrl(request.getWebsiteUrl())
                .launchDate(request.getLaunchDate())
                .description(request.getDescription())
                .coingeckoId(request.getCoingeckoId())
                .category("Layer 1")
                .projectStatus("ACTIVE")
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
                .map(this::mapAssetWithDetails)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getActiveTradingAssets() {
        return assetRepository.findByTradingStatus(AssetStatus.ENABLED).stream()
                .map(this::mapAssetWithDetails)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        return mapAssetWithDetails(asset);
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetById(Long id) {
        AssetEntity asset = assetRepository.findById(id)
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with id: " + id));
        return mapAssetWithDetails(asset);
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
    @Transactional
    public List<CoinDetailResponse> getListedCoins() {
        if (assetRepository.count() == 0) {
            seedDefaultAssetsIfEmpty();
        }

        List<AssetEntity> assets = assetRepository.findByTradingStatus(AssetStatus.ENABLED);
        if (assets.isEmpty()) {
            assets = assetRepository.findAll();
        }

        return assets.stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
                    return mapToCoinDetailResponse(asset, networks, fees, stats);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CoinDetailResponse getCoinDetail(String symbol) {
        if (assetRepository.count() == 0) {
            seedDefaultAssetsIfEmpty();
        }
        AssetEntity asset = findAssetOrThrow(symbol);
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
        CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
        return mapToCoinDetailResponse(asset, networks, fees, stats);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getMarketOverview() {
        return getAllAssets();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTrendingAssets() {
        return getAllAssets().stream()
                .sorted((a, b) -> {
                    BigDecimal v1 = a.getMarketStats() != null && a.getMarketStats().getVolume24h() != null ? a.getMarketStats().getVolume24h() : BigDecimal.ZERO;
                    BigDecimal v2 = b.getMarketStats() != null && b.getMarketStats().getVolume24h() != null ? b.getMarketStats().getVolume24h() : BigDecimal.ZERO;
                    return v2.compareTo(v1);
                })
                .limit(10)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTopGainers() {
        return getAllAssets().stream()
                .filter(a -> a.getMarketStats() != null && a.getMarketStats().getChange24h() != null)
                .sorted((a, b) -> b.getMarketStats().getChange24h().compareTo(a.getMarketStats().getChange24h()))
                .limit(10)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTopLosers() {
        return getAllAssets().stream()
                .filter(a -> a.getMarketStats() != null && a.getMarketStats().getChange24h() != null)
                .sorted(Comparator.comparing(a -> a.getMarketStats().getChange24h()))
                .limit(10)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> searchAssets(String query) {
        if (query == null || query.isBlank()) {
            return getAllAssets();
        }
        String q = query.trim().toUpperCase();
        return getAllAssets().stream()
                .filter(a -> a.getSymbol().toUpperCase().contains(q) 
                          || a.getName().toUpperCase().contains(q)
                          || (a.getSlug() != null && a.getSlug().toUpperCase().contains(q)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockchainNetworkResponse> getAllNetworks() {
        return blockchainNetworkRepository.findAll().stream()
                .map(n -> BlockchainNetworkResponse.builder()
                        .id(n.getId())
                        .networkId(n.getNetworkId())
                        .networkName(n.getNetworkName())
                        .blockchainType(n.getBlockchainType())
                        .nativeAsset(n.getNativeAsset())
                        .rpcEndpoint(n.getRpcEndpoint())
                        .explorerUrl(n.getExplorerUrl())
                        .chainId(n.getChainId())
                        .confirmationCount(n.getConfirmationCount())
                        .isActive(n.getIsActive())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetContractResponse> getAllContracts() {
        return contractRepository.findAll().stream()
                .map(c -> AssetContractResponse.builder()
                        .id(c.getId())
                        .assetId(c.getAssetId())
                        .symbol(c.getSymbol())
                        .networkId(c.getNetworkId())
                        .contractAddress(c.getContractAddress())
                        .tokenStandard(c.getTokenStandard())
                        .decimals(c.getDecimals())
                        .isVerified(c.getIsVerified())
                        .createdAt(c.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getAssetsByMarketCap() {
        return getAllAssets().stream()
                .sorted((a, b) -> {
                    BigDecimal m1 = a.getMarketStats() != null && a.getMarketStats().getMarketCap() != null ? a.getMarketStats().getMarketCap() : BigDecimal.ZERO;
                    BigDecimal m2 = b.getMarketStats() != null && b.getMarketStats().getMarketCap() != null ? b.getMarketStats().getMarketCap() : BigDecimal.ZERO;
                    return m2.compareTo(m1);
                })
                .toList();
    }

    @Override
    @Transactional
    public AssetResponse enableAsset(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setTradingStatus(AssetStatus.ENABLED);
        asset.setDepositStatus(AssetStatus.ENABLED);
        asset.setWithdrawalStatus(AssetStatus.ENABLED);
        asset.setProjectStatus("ACTIVE");
        assetRepository.save(asset);
        eventPublisher.publishAssetEnabled(asset.getSymbol());
        return mapAssetWithDetails(asset);
    }

    @Override
    @Transactional
    public AssetResponse disableAsset(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setTradingStatus(AssetStatus.DISABLED);
        asset.setDepositStatus(AssetStatus.DISABLED);
        asset.setWithdrawalStatus(AssetStatus.DISABLED);
        asset.setProjectStatus("SUSPENDED");
        assetRepository.save(asset);
        eventPublisher.publishAssetDisabled(asset.getSymbol());
        return mapAssetWithDetails(asset);
    }

    @Override
    @Transactional
    public AssetContractResponse updateContract(String symbol, UpdateContractRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        String netId = request.getNetworkId().trim().toUpperCase();

        AssetContractEntity contract = contractRepository
                .findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(asset.getSymbol(), netId)
                .orElseGet(() -> AssetContractEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .networkId(netId)
                        .build());

        contract.setContractAddress(request.getContractAddress().trim());
        contract.setTokenStandard(request.getTokenStandard().trim().toUpperCase());
        contract.setDecimals(request.getDecimals() != null ? request.getDecimals() : asset.getDecimals());
        contract.setIsVerified(request.getIsVerified() != null ? request.getIsVerified() : true);

        AssetContractEntity saved = contractRepository.save(contract);
        eventPublisher.publishAssetUpdated(asset);
        return AssetContractResponse.builder()
                .id(saved.getId())
                .assetId(saved.getAssetId())
                .symbol(saved.getSymbol())
                .networkId(saved.getNetworkId())
                .contractAddress(saved.getContractAddress())
                .tokenStandard(saved.getTokenStandard())
                .decimals(saved.getDecimals())
                .isVerified(saved.getIsVerified())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public AssetResponse updateMetadata(String symbol, UpdateMetadataRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (request.getName() != null) asset.setName(request.getName().trim());
        if (request.getSlug() != null) asset.setSlug(request.getSlug().trim());
        if (request.getCategory() != null) asset.setCategory(request.getCategory().trim());
        if (request.getDescription() != null) asset.setDescription(request.getDescription().trim());
        if (request.getIconUrl() != null) asset.setIconUrl(request.getIconUrl().trim());
        if (request.getWebsiteUrl() != null) asset.setWebsiteUrl(request.getWebsiteUrl().trim());
        if (request.getWhitepaperUrl() != null) asset.setWhitepaperUrl(request.getWhitepaperUrl().trim());
        if (request.getExplorerUrl() != null) asset.setExplorerUrl(request.getExplorerUrl().trim());
        if (request.getProjectStatus() != null) asset.setProjectStatus(request.getProjectStatus().trim().toUpperCase());
        if (request.getCoingeckoId() != null) asset.setCoingeckoId(request.getCoingeckoId().trim());
        if (request.getCoinmarketcapId() != null) asset.setCoinmarketcapId(request.getCoinmarketcapId().trim());

        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishAssetUpdated(saved);
        return mapAssetWithDetails(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeListingResponse> getExchangeListings(String symbol) {
        return listingRepository.findBySymbolIgnoreCase(symbol).stream()
                .map(l -> ExchangeListingResponse.builder()
                        .symbol(l.getSymbol())
                        .exchangeName(l.getExchangeName())
                        .tradingPair(l.getTradingPair())
                        .listingDate(l.getListingDate())
                        .liquidityScore(l.getLiquidityScore())
                        .volumeScore(l.getVolumeScore())
                        .status(l.getStatus())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AssetPlatformStatsResponse getPlatformAssetStats() {
        long total = assetRepository.count();
        long activeTrading = assetRepository.findByTradingStatus(AssetStatus.ENABLED).size();
        long networks = blockchainNetworkRepository.count();
        long contracts = contractRepository.count();
        long listings = listingRepository.count();

        BigDecimal totalMarketCap = BigDecimal.ZERO;
        BigDecimal totalVolume = BigDecimal.ZERO;

        for (AssetEntity a : assetRepository.findAll()) {
            CoinMarketStats s = marketDataService.getMarketStats(a.getSymbol());
            if (s != null) {
                if (s.getMarketCap() != null) totalMarketCap = totalMarketCap.add(s.getMarketCap());
                if (s.getVolume24h() != null) totalVolume = totalVolume.add(s.getVolume24h());
            }
        }

        return AssetPlatformStatsResponse.builder()
                .totalAssets(total)
                .activeTradingAssets(activeTrading)
                .supportedNetworks(networks)
                .registeredContracts(contracts)
                .activeExchangeListings(listings)
                .totalMarketCapUsd(totalMarketCap)
                .total24hVolumeUsd(totalVolume)
                .build();
    }

    @Override
    @Transactional
    public AssetDiscoverySummary triggerDiscoverySync() {
        return discoveryService.runDiscoveryAndSync();
    }

    @Override
    public void validateDepositSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently disabled for " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit on " + blockchain + " is disabled for " + symbol);
        }

        if (amount != null && amount.compareTo(network.getMinDeposit()) < 0) {
            throw new InvalidAssetOperationException("Deposit amount " + amount + " is below minimum " + network.getMinDeposit());
        }
    }

    @Override
    public void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently disabled for " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal on " + blockchain + " is disabled for " + symbol);
        }

        if (amount != null && amount.compareTo(network.getMinWithdrawal()) < 0) {
            throw new InvalidAssetOperationException("Withdrawal amount " + amount + " is below minimum " + network.getMinWithdrawal());
        }

        if (amount != null && asset.getMaxWithdrawal24h() != null && amount.compareTo(asset.getMaxWithdrawal24h()) > 0) {
            throw new InvalidAssetOperationException("Withdrawal amount " + amount + " exceeds 24-hour limit of " + asset.getMaxWithdrawal24h());
        }
    }

    private AssetResponse mapAssetWithDetails(AssetEntity asset) {
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());

        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());

        AssetResponse res = mapToAssetResponse(asset, networks, fees);

        // Populate contracts
        List<AssetContractResponse> contracts = contractRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(c -> AssetContractResponse.builder()
                        .id(c.getId())
                        .assetId(c.getAssetId())
                        .symbol(c.getSymbol())
                        .networkId(c.getNetworkId())
                        .contractAddress(c.getContractAddress())
                        .tokenStandard(c.getTokenStandard())
                        .decimals(c.getDecimals())
                        .isVerified(c.getIsVerified())
                        .createdAt(c.getCreatedAt())
                        .build())
                .toList();
        res.setContracts(contracts);

        // Populate supply
        supplyRepository.findBySymbolIgnoreCase(asset.getSymbol()).ifPresent(s -> {
            res.setSupply(AssetSupplyResponse.builder()
                    .symbol(s.getSymbol())
                    .totalSupply(s.getTotalSupply())
                    .circulatingSupply(s.getCirculatingSupply())
                    .maxSupply(s.getMaxSupply())
                    .burnedSupply(s.getBurnedSupply())
                    .lockedSupply(s.getLockedSupply())
                    .treasurySupply(s.getTreasurySupply())
                    .lastSyncedAt(s.getLastSyncedAt())
                    .build());
        });

        // Populate market stats
        CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
        res.setMarketStats(stats);

        // Populate listings
        List<ExchangeListingResponse> listings = listingRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(l -> ExchangeListingResponse.builder()
                        .symbol(l.getSymbol())
                        .exchangeName(l.getExchangeName())
                        .tradingPair(l.getTradingPair())
                        .listingDate(l.getListingDate())
                        .liquidityScore(l.getLiquidityScore())
                        .volumeScore(l.getVolumeScore())
                        .status(l.getStatus())
                        .build())
                .toList();
        res.setExchangeListings(listings);

        // Populate wallet support
        List<AssetWalletSupportResponse> walletSupport = walletSupportRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(w -> AssetWalletSupportResponse.builder()
                        .symbol(w.getSymbol())
                        .networkId(w.getNetworkId())
                        .depositEnabled(w.getDepositEnabled())
                        .withdrawalEnabled(w.getWithdrawalEnabled())
                        .tradingEnabled(w.getTradingEnabled())
                        .memoRequired(w.getMemoRequired())
                        .minConfirmations(w.getMinConfirmations())
                        .withdrawalFee(w.getWithdrawalFee())
                        .build())
                .toList();
        res.setWalletSupport(walletSupport);

        return res;
    }

    private AssetEntity findAssetOrThrow(String symbol) {
        return assetRepository.findBySymbolIgnoreCase(symbol.trim().toUpperCase())
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with symbol: " + symbol));
    }

    private AssetNetworkEntity findNetworkOrThrow(Long assetId, String blockchain) {
        return networkRepository.findByAssetIdAndBlockchainIgnoreCase(assetId, blockchain.trim().toUpperCase())
                .orElseThrow(() -> new NetworkNotFoundException("Network " + blockchain + " not found for asset id: " + assetId));
    }

    private AssetResponse mapToAssetResponse(AssetEntity asset, List<AssetNetworkResponse> networks, List<FeeScheduleResponse> fees) {
        return AssetResponse.builder()
                .id(asset.getId())
                .symbol(asset.getSymbol())
                .name(asset.getName())
                .slug(asset.getSlug() != null ? asset.getSlug() : asset.getName().toLowerCase().replace(" ", "-"))
                .category(asset.getCategory() != null ? asset.getCategory() : "Layer 1")
                .decimals(asset.getDecimals())
                .iconUrl(asset.getIconUrl())
                .websiteUrl(asset.getWebsiteUrl())
                .whitepaperUrl(asset.getWhitepaperUrl())
                .explorerUrl(asset.getExplorerUrl())
                .projectStatus(asset.getProjectStatus() != null ? asset.getProjectStatus() : "ACTIVE")
                .launchDate(asset.getLaunchDate())
                .description(asset.getDescription())
                .coingeckoId(asset.getCoingeckoId())
                .coinmarketcapId(asset.getCoinmarketcapId())
                .depositStatus(asset.getDepositStatus())
                .withdrawalStatus(asset.getWithdrawalStatus())
                .tradingStatus(asset.getTradingStatus())
                .minDeposit(asset.getMinDeposit())
                .minWithdrawal(asset.getMinWithdrawal())
                .maxWithdrawal24h(asset.getMaxWithdrawal24h())
                .isBaseQuote(asset.getIsBaseQuote())
                .networks(networks)
                .feeSchedules(fees)
                .createdAt(asset.getCreatedAt())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }

    private CoinDetailResponse mapToCoinDetailResponse(AssetEntity asset, List<AssetNetworkResponse> networks,
                                                      List<FeeScheduleResponse> feeSchedules, CoinMarketStats stats) {
        return CoinDetailResponse.builder()
                .id(asset.getId())
                .symbol(asset.getSymbol())
                .name(asset.getName())
                .decimals(asset.getDecimals())
                .iconUrl(asset.getIconUrl())
                .websiteUrl(asset.getWebsiteUrl())
                .launchDate(asset.getLaunchDate())
                .description(asset.getDescription())
                .coingeckoId(asset.getCoingeckoId())
                .currentPriceUsd(stats.getPrice())
                .change24hPercent(stats.getChange24h())
                .high24h(stats.getHigh24h())
                .low24h(stats.getLow24h())
                .volume24hUsd(stats.getVolume24h())
                .marketCapUsd(stats.getMarketCap())
                .circulatingSupply(stats.getCirculatingSupply())
                .totalSupply(stats.getTotalSupply())
                .maxSupply(stats.getMaxSupply())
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

    @Override
    @Transactional
    public void seedDefaultAssetsIfEmpty() {
        if (assetRepository.count() > 0) return;
        log.info("Triggering comprehensive Asset Discovery & Seed Engine...");
        discoveryService.runDiscoveryAndSync();
    }
}
