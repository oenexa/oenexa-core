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
    List<AssetNetworkResponse> getNetworksBySymbol(String symbol);
    List<FeeScheduleResponse> getFeeSchedulesBySymbol(String symbol);

    List<CoinDetailResponse> getListedCoins();
    CoinDetailResponse getCoinDetail(String symbol);
    void seedDefaultAssetsIfEmpty();

    void validateDepositSupported(String symbol, String blockchain, BigDecimal amount);
    void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount);
}
