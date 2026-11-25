package org.oenexa.asset.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.*;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.DuplicateAssetException;
import org.oenexa.asset.kafka.AssetEventPublisher;
import org.oenexa.asset.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssetServiceImpl implements AssetService {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final AssetEventPublisher eventPublisher;
    private final AssetContractRepository contractRepository;
    private final AssetDiscoveryService discoveryService;
    private final AssetResponseMapper responseMapper;
    private final AssetQueryHelper queryHelper;
    private final AssetCatalogQueryService catalogQueryService;
    private final AssetConfigurationHelper configHelper;

    @PostConstruct
    public void init() {
        if (assetRepository.count() == 0) {
            log.info("Asset repository is empty. Initializing default cryptocurrency assets...");
            seedDefaultAssetsIfEmpty();
        }
    }

    @Override
    @Transactional
    public AssetResponse createAsset(CreateAssetRequest request) {
        String symbol = request.getSymbol().trim().toUpperCase(Locale.ROOT);
        if (assetRepository.existsBySymbolIgnoreCase(symbol)) {
            throw new DuplicateAssetException("Asset with symbol " + symbol + " already exists");
        }

        AssetEntity asset = configHelper.buildNewAsset(request, symbol);

        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishAssetCreated(saved);
        return responseMapper.mapToAssetResponse(saved, List.of(), List.of());
    }

    @Override
    @Transactional
    public AssetNetworkResponse configureNetwork(String symbol, ConfigureNetworkRequest request) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        String blockchain = request.getBlockchain().trim().toUpperCase(Locale.ROOT);
        AssetNetworkEntity network = configHelper.prepareNetwork(asset, blockchain, request, networkRepository);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishNetworkConfigured(saved, asset.getSymbol());
        return responseMapper.mapToNetworkResponse(saved);
    }

    @Override
    @Transactional
    public FeeScheduleResponse configureFees(String symbol, ConfigureFeesRequest request) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        FeeScheduleEntity fee = configHelper.prepareFeeSchedule(asset, request, feeRepository);
        FeeScheduleEntity saved = feeRepository.save(fee);
        eventPublisher.publishFeesConfigured(saved, asset.getSymbol());
        return responseMapper.mapToFeeResponse(saved);
    }

    @Override
    @Transactional
    public AssetResponse setDepositStatus(String symbol, AssetStatus status) {
        return updateAssetStatus(symbol, "DEPOSIT", status, asset -> asset.setDepositStatus(status));
    }

    @Override
    @Transactional
    public AssetResponse setWithdrawalStatus(String symbol, AssetStatus status) {
        return updateAssetStatus(symbol, "WITHDRAWAL", status, asset -> asset.setWithdrawalStatus(status));
    }

    @Override
    @Transactional
    public AssetResponse setTradingStatus(String symbol, AssetStatus status) {
        return updateAssetStatus(symbol, "TRADING", status, asset -> asset.setTradingStatus(status));
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkDepositStatus(String symbol, String blockchain, AssetStatus status) {
        return updateNetworkStatus(symbol, blockchain, "NETWORK_DEPOSIT_", status, net -> net.setDepositStatus(status));
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkWithdrawalStatus(String symbol, String blockchain, AssetStatus status) {
        return updateNetworkStatus(symbol, blockchain, "NETWORK_WITHDRAWAL_", status, net -> net.setWithdrawalStatus(status));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getAllAssets() {
        return catalogQueryService.getAllAssets();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getActiveTradingAssets() {
        return catalogQueryService.getActiveTradingAssets();
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetBySymbol(String symbol) {
        return queryHelper.mapAssetWithDetails(queryHelper.findAssetOrThrow(symbol));
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetById(Long id) {
        AssetEntity asset = assetRepository.findById(id)
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with id: " + id));
        return queryHelper.mapAssetWithDetails(asset);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetNetworkResponse> getNetworksBySymbol(String symbol) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        return networkRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToNetworkResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeeScheduleResponse> getFeeSchedulesBySymbol(String symbol) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        return feeRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToFeeResponse)
                .toList();
    }

    @Override
    @Transactional
    public List<CoinDetailResponse> getListedCoins() {
        return catalogQueryService.getListedCoins(this::seedDefaultAssetsIfEmpty);
    }

    @Override
    @Transactional
    public CoinDetailResponse getCoinDetail(String symbol) {
        return catalogQueryService.getCoinDetail(symbol, this::seedDefaultAssetsIfEmpty);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getMarketOverview() {
        return catalogQueryService.getAllAssets();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTrendingAssets() {
        return catalogQueryService.getTrendingAssets();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTopGainers() {
        return catalogQueryService.getTopGainers();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getTopLosers() {
        return catalogQueryService.getTopLosers();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> searchAssets(String query) {
        return catalogQueryService.searchAssets(query);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockchainNetworkResponse> getAllNetworks() {
        return catalogQueryService.getAllNetworks();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetContractResponse> getAllContracts() {
        return catalogQueryService.getAllContracts();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getAssetsByMarketCap() {
        return catalogQueryService.getAssetsByMarketCap();
    }

    @Override
    @Transactional
    public AssetResponse enableAsset(String symbol) {
        return toggleAssetLifecycle(symbol, AssetStatus.ENABLED, "ACTIVE", true);
    }

    @Override
    @Transactional
    public AssetResponse disableAsset(String symbol) {
        return toggleAssetLifecycle(symbol, AssetStatus.DISABLED, "SUSPENDED", false);
    }

    @Override
    @Transactional
    public AssetContractResponse updateContract(String symbol, UpdateContractRequest request) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        AssetContractEntity contract = configHelper.prepareContract(asset, request, contractRepository);
        AssetContractEntity saved = contractRepository.save(contract);
        eventPublisher.publishAssetUpdated(asset);
        return responseMapper.mapToContractResponse(saved);
    }

    @Override
    @Transactional
    public AssetResponse updateMetadata(String symbol, UpdateMetadataRequest request) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        configHelper.applyMetadataUpdates(asset, request);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishAssetUpdated(saved);
        return queryHelper.mapAssetWithDetails(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeListingResponse> getExchangeListings(String symbol) {
        return catalogQueryService.getExchangeListings(symbol);
    }

    @Override
    @Transactional(readOnly = true)
    public AssetPlatformStatsResponse getPlatformAssetStats() {
        return catalogQueryService.getPlatformAssetStats();
    }

    @Override
    @Transactional
    public AssetDiscoverySummary triggerDiscoverySync() {
        return discoveryService.runDiscoveryAndSync();
    }

    @Override
    public void validateDepositSupported(String symbol, String blockchain, BigDecimal amount) {
        catalogQueryService.validateDepositSupported(symbol, blockchain, amount);
    }

    @Override
    public void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount) {
        catalogQueryService.validateWithdrawalSupported(symbol, blockchain, amount);
    }

    @Override
    @Transactional
    public void seedDefaultAssetsIfEmpty() {
        if (assetRepository.count() > 0) {
            return;
        }
        discoveryService.runDiscoveryAndSync();
    }

    private AssetResponse toggleAssetLifecycle(String symbol, AssetStatus status, String projectStatus, boolean enabled) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        asset.setTradingStatus(status);
        asset.setDepositStatus(status);
        asset.setWithdrawalStatus(status);
        asset.setProjectStatus(projectStatus);
        assetRepository.save(asset);
        if (enabled) {
            eventPublisher.publishAssetEnabled(asset.getSymbol());
        } else {
            eventPublisher.publishAssetDisabled(asset.getSymbol());
        }
        return queryHelper.mapAssetWithDetails(asset);
    }

    private AssetResponse updateAssetStatus(String symbol, String channel, AssetStatus status, Consumer<AssetEntity> updater) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        updater.accept(asset);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(saved.getSymbol(), channel, status);
        return queryHelper.mapAssetWithDetails(saved);
    }

    private AssetNetworkResponse updateNetworkStatus(
            String symbol,
            String blockchain,
            String eventPrefix,
            AssetStatus status,
            Consumer<AssetNetworkEntity> updater
    ) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        AssetNetworkEntity network = queryHelper.findNetworkOrThrow(asset.getId(), blockchain);
        updater.accept(network);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishStatusChanged(asset.getSymbol(), eventPrefix + blockchain, status);
        return responseMapper.mapToNetworkResponse(saved);
    }
}
