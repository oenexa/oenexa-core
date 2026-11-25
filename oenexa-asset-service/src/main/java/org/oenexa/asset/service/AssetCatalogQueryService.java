package org.oenexa.asset.service;

import lombok.RequiredArgsConstructor;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.repository.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Handles asset market rankings, search filtering, platform statistics, and transfer validations.
 */
@Component
@RequiredArgsConstructor
public class AssetCatalogQueryService {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final BlockchainNetworkRepository blockchainNetworkRepository;
    private final AssetContractRepository contractRepository;
    private final AssetExchangeListingRepository listingRepository;
    private final CoinMarketDataService marketDataService;
    private final AssetResponseMapper responseMapper;
    private final AssetQueryHelper queryHelper;

    public List<AssetResponse> getAllAssets() {
        return queryHelper.mapAssetsWithDetailsBatch(assetRepository.findAll());
    }

    public List<AssetResponse> getActiveTradingAssets() {
        return queryHelper.mapAssetsWithDetailsBatch(assetRepository.findByTradingStatus(AssetStatus.ENABLED));
    }

    public List<CoinDetailResponse> getListedCoins(Runnable seedIfEmpty) {
        if (assetRepository.count() == 0) {
            seedIfEmpty.run();
        }
        List<AssetEntity> assets = assetRepository.findByTradingStatus(AssetStatus.ENABLED);
        if (assets.isEmpty()) {
            assets = assetRepository.findAll();
        }
        return queryHelper.mapCoinDetailsBatch(assets);
    }

    public CoinDetailResponse getCoinDetail(String symbol, Runnable seedIfEmpty) {
        if (assetRepository.count() == 0) {
            seedIfEmpty.run();
        }
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToNetworkResponse)
                .toList();
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToFeeResponse)
                .toList();
        return responseMapper.mapToCoinDetailResponse(asset, networks, fees, marketDataService.getMarketStats(asset.getSymbol()));
    }

    public List<AssetResponse> getTrendingAssets() {
        return getAllAssets().stream()
                .sorted((a, b) -> metricOrZero(b.getMarketStats() != null ? b.getMarketStats().getVolume24h() : null)
                        .compareTo(metricOrZero(a.getMarketStats() != null ? a.getMarketStats().getVolume24h() : null)))
                .limit(10)
                .toList();
    }

    public List<AssetResponse> getTopGainers() {
        return getAllAssets().stream()
                .filter(a -> a.getMarketStats() != null && a.getMarketStats().getChange24h() != null)
                .sorted((a, b) -> b.getMarketStats().getChange24h().compareTo(a.getMarketStats().getChange24h()))
                .limit(10)
                .toList();
    }

    public List<AssetResponse> getTopLosers() {
        return getAllAssets().stream()
                .filter(a -> a.getMarketStats() != null && a.getMarketStats().getChange24h() != null)
                .sorted(Comparator.comparing(a -> a.getMarketStats().getChange24h()))
                .limit(10)
                .toList();
    }

    public List<AssetResponse> searchAssets(String query) {
        if (query == null || query.isBlank()) {
            return getAllAssets();
        }
        String q = query.trim().toUpperCase(Locale.ROOT);
        return getAllAssets().stream()
                .filter(a -> a.getSymbol().toUpperCase(Locale.ROOT).contains(q)
                        || a.getName().toUpperCase(Locale.ROOT).contains(q)
                        || (a.getSlug() != null && a.getSlug().toUpperCase(Locale.ROOT).contains(q)))
                .toList();
    }

    public List<BlockchainNetworkResponse> getAllNetworks() {
        return blockchainNetworkRepository.findAll().stream()
                .map(responseMapper::mapToBlockchainNetworkResponse)
                .toList();
    }

    public List<AssetContractResponse> getAllContracts() {
        return contractRepository.findAll().stream()
                .map(responseMapper::mapToContractResponse)
                .toList();
    }

    public List<AssetResponse> getAssetsByMarketCap() {
        return getAllAssets().stream()
                .sorted((a, b) -> metricOrZero(b.getMarketStats() != null ? b.getMarketStats().getMarketCap() : null)
                        .compareTo(metricOrZero(a.getMarketStats() != null ? a.getMarketStats().getMarketCap() : null)))
                .toList();
    }

    public List<ExchangeListingResponse> getExchangeListings(String symbol) {
        return listingRepository.findBySymbolIgnoreCase(symbol).stream()
                .map(responseMapper::mapToListingResponse)
                .toList();
    }

    public AssetPlatformStatsResponse getPlatformAssetStats() {
        long total = assetRepository.count();
        long activeTrading = assetRepository.findByTradingStatus(AssetStatus.ENABLED).size();
        long networks = blockchainNetworkRepository.count();
        long contracts = contractRepository.count();
        long listings = listingRepository.count();

        BigDecimal totalMarketCap = BigDecimal.ZERO;
        BigDecimal totalVolume = BigDecimal.ZERO;

        for (AssetEntity asset : assetRepository.findAll()) {
            CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
            if (stats != null) {
                if (stats.getMarketCap() != null) totalMarketCap = totalMarketCap.add(stats.getMarketCap());
                if (stats.getVolume24h() != null) totalVolume = totalVolume.add(stats.getVolume24h());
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

    public void validateDepositSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        if (asset.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently disabled for " + symbol);
        }

        AssetNetworkEntity network = queryHelper.findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit on " + blockchain + " is disabled for " + symbol);
        }

        if (amount != null && amount.compareTo(network.getMinDeposit()) < 0) {
            throw new InvalidAssetOperationException("Deposit amount " + amount + " is below minimum " + network.getMinDeposit());
        }
    }

    public void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = queryHelper.findAssetOrThrow(symbol);
        if (asset.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently disabled for " + symbol);
        }

        AssetNetworkEntity network = queryHelper.findNetworkOrThrow(asset.getId(), blockchain);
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

    private BigDecimal metricOrZero(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
