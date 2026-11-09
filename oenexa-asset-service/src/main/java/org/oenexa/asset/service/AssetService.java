package org.oenexa.asset.service;

import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetStatus;

import java.math.BigDecimal;
import java.util.List;

public interface AssetService {
    AssetResponse createAsset(CreateAssetRequest request);
    AssetNetworkResponse configureNetwork(String symbol, ConfigureNetworkRequest request);
    FeeScheduleResponse configureFees(String symbol, ConfigureFeesRequest request);

    AssetResponse setDepositStatus(String symbol, AssetStatus status);
    AssetResponse setWithdrawalStatus(String symbol, AssetStatus status);
    AssetResponse setTradingStatus(String symbol, AssetStatus status);

    AssetNetworkResponse setNetworkDepositStatus(String symbol, String blockchain, AssetStatus status);
    AssetNetworkResponse setNetworkWithdrawalStatus(String symbol, String blockchain, AssetStatus status);

    List<AssetResponse> getAllAssets();
    List<AssetResponse> getActiveTradingAssets();
    AssetResponse getAssetBySymbol(String symbol);
    AssetResponse getAssetById(Long id);
    List<AssetNetworkResponse> getNetworksBySymbol(String symbol);
    List<FeeScheduleResponse> getFeeSchedulesBySymbol(String symbol);

    List<CoinDetailResponse> getListedCoins();
    CoinDetailResponse getCoinDetail(String symbol);
    void seedDefaultAssetsIfEmpty();

    void validateDepositSupported(String symbol, String blockchain, BigDecimal amount);
    void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount);

    // Global Asset Registry Public & Admin operations
    List<AssetResponse> getMarketOverview();
    List<AssetResponse> getTrendingAssets();
    List<AssetResponse> getTopGainers();
    List<AssetResponse> getTopLosers();
    List<AssetResponse> searchAssets(String query);
    List<BlockchainNetworkResponse> getAllNetworks();
    List<AssetContractResponse> getAllContracts();
    List<AssetResponse> getAssetsByMarketCap();
    AssetResponse enableAsset(String symbol);
    AssetResponse disableAsset(String symbol);
    AssetContractResponse updateContract(String symbol, UpdateContractRequest request);
    AssetResponse updateMetadata(String symbol, UpdateMetadataRequest request);
    List<ExchangeListingResponse> getExchangeListings(String symbol);
    AssetPlatformStatsResponse getPlatformAssetStats();
    AssetDiscoverySummary triggerDiscoverySync();
}
