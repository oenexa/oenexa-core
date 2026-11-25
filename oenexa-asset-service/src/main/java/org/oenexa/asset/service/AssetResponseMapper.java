package org.oenexa.asset.service;

import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.*;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Centralizes conversion from asset domain entities to public and admin API DTOs.
 */
@Component
public class AssetResponseMapper {

    public AssetResponse mapToAssetResponse(
            AssetEntity asset,
            List<AssetNetworkResponse> networks,
            List<FeeScheduleResponse> fees
    ) {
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

    public CoinDetailResponse mapToCoinDetailResponse(
            AssetEntity asset,
            List<AssetNetworkResponse> networks,
            List<FeeScheduleResponse> feeSchedules,
            CoinMarketStats stats
    ) {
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

    public AssetNetworkResponse mapToNetworkResponse(AssetNetworkEntity network) {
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

    public FeeScheduleResponse mapToFeeResponse(FeeScheduleEntity fee) {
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

    public AssetContractResponse mapToContractResponse(AssetContractEntity contract) {
        return AssetContractResponse.builder()
                .id(contract.getId())
                .assetId(contract.getAssetId())
                .symbol(contract.getSymbol())
                .networkId(contract.getNetworkId())
                .contractAddress(contract.getContractAddress())
                .tokenStandard(contract.getTokenStandard())
                .decimals(contract.getDecimals())
                .isVerified(contract.getIsVerified())
                .createdAt(contract.getCreatedAt())
                .build();
    }

    public AssetSupplyResponse mapToSupplyResponse(AssetSupplyEntity supply) {
        return AssetSupplyResponse.builder()
                .symbol(supply.getSymbol())
                .totalSupply(supply.getTotalSupply())
                .circulatingSupply(supply.getCirculatingSupply())
                .maxSupply(supply.getMaxSupply())
                .burnedSupply(supply.getBurnedSupply())
                .lockedSupply(supply.getLockedSupply())
                .treasurySupply(supply.getTreasurySupply())
                .lastSyncedAt(supply.getLastSyncedAt())
                .build();
    }

    public ExchangeListingResponse mapToListingResponse(AssetExchangeListingEntity listing) {
        return ExchangeListingResponse.builder()
                .symbol(listing.getSymbol())
                .exchangeName(listing.getExchangeName())
                .tradingPair(listing.getTradingPair())
                .listingDate(listing.getListingDate())
                .liquidityScore(listing.getLiquidityScore())
                .volumeScore(listing.getVolumeScore())
                .status(listing.getStatus())
                .build();
    }

    public AssetWalletSupportResponse mapToWalletSupportResponse(AssetWalletSupportEntity walletSupport) {
        return AssetWalletSupportResponse.builder()
                .symbol(walletSupport.getSymbol())
                .networkId(walletSupport.getNetworkId())
                .depositEnabled(walletSupport.getDepositEnabled())
                .withdrawalEnabled(walletSupport.getWithdrawalEnabled())
                .tradingEnabled(walletSupport.getTradingEnabled())
                .memoRequired(walletSupport.getMemoRequired())
                .minConfirmations(walletSupport.getMinConfirmations())
                .withdrawalFee(walletSupport.getWithdrawalFee())
                .build();
    }

    public BlockchainNetworkResponse mapToBlockchainNetworkResponse(BlockchainNetworkEntity network) {
        return BlockchainNetworkResponse.builder()
                .id(network.getId())
                .networkId(network.getNetworkId())
                .networkName(network.getNetworkName())
                .blockchainType(network.getBlockchainType())
                .nativeAsset(network.getNativeAsset())
                .rpcEndpoint(network.getRpcEndpoint())
                .explorerUrl(network.getExplorerUrl())
                .chainId(network.getChainId())
                .confirmationCount(network.getConfirmationCount())
                .isActive(network.getIsActive())
                .build();
    }
}
