package org.oenexa.asset.service;

import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.*;
import org.oenexa.asset.repository.AssetContractRepository;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;

@Component
public class AssetConfigurationHelper {

    public AssetEntity buildNewAsset(CreateAssetRequest request, String symbol) {
        return AssetEntity.builder()
                .symbol(symbol)
                .name(request.getName().trim())
                .slug(request.getName().trim().toLowerCase(Locale.ROOT).replace(" ", "-"))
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
    }

    public AssetNetworkEntity prepareNetwork(
            AssetEntity asset,
            String blockchain,
            ConfigureNetworkRequest request,
            AssetNetworkRepository repository
    ) {
        AssetNetworkEntity network = repository
                .findByAssetIdAndBlockchainIgnoreCase(asset.getId(), blockchain)
                .orElse(null);

        if (network == null) {
            return AssetNetworkEntity.builder()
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
        }

        network.setNetworkName(request.getNetworkName().trim());
        network.setContractAddress(request.getContractAddress());
        network.setDecimals(request.getDecimals());
        if (request.getMinDeposit() != null) network.setMinDeposit(request.getMinDeposit());
        if (request.getMinWithdrawal() != null) network.setMinWithdrawal(request.getMinWithdrawal());
        if (request.getWithdrawalFee() != null) network.setWithdrawalFee(request.getWithdrawalFee());
        if (request.getConfirmationCount() != null) network.setConfirmationCount(request.getConfirmationCount());
        if (request.getMemoRequired() != null) network.setMemoRequired(request.getMemoRequired());
        if (request.getGasLimit() != null) network.setGasLimit(request.getGasLimit());
        return network;
    }

    public FeeScheduleEntity prepareFeeSchedule(
            AssetEntity asset,
            ConfigureFeesRequest request,
            FeeScheduleRepository repository
    ) {
        String tier = request.getTier().trim().toUpperCase(Locale.ROOT);
        FeeScheduleEntity fee = repository
                .findByAssetIdAndNetworkIdAndTierIgnoreCase(asset.getId(), request.getNetworkId(), tier)
                .orElse(null);

        if (fee == null) {
            return FeeScheduleEntity.builder()
                    .assetId(asset.getId())
                    .networkId(request.getNetworkId())
                    .tier(tier)
                    .makerFeePercent(request.getMakerFeePercent() != null ? request.getMakerFeePercent() : BigDecimal.ZERO)
                    .takerFeePercent(request.getTakerFeePercent() != null ? request.getTakerFeePercent() : new BigDecimal("0.05"))
                    .fixedWithdrawalFee(request.getFixedWithdrawalFee() != null ? request.getFixedWithdrawalFee() : BigDecimal.ZERO)
                    .percentageWithdrawalFee(request.getPercentageWithdrawalFee() != null ? request.getPercentageWithdrawalFee() : BigDecimal.ZERO)
                    .build();
        }

        if (request.getMakerFeePercent() != null) fee.setMakerFeePercent(request.getMakerFeePercent());
        if (request.getTakerFeePercent() != null) fee.setTakerFeePercent(request.getTakerFeePercent());
        if (request.getFixedWithdrawalFee() != null) fee.setFixedWithdrawalFee(request.getFixedWithdrawalFee());
        if (request.getPercentageWithdrawalFee() != null) fee.setPercentageWithdrawalFee(request.getPercentageWithdrawalFee());
        return fee;
    }

    public AssetContractEntity prepareContract(
            AssetEntity asset,
            UpdateContractRequest request,
            AssetContractRepository repository
    ) {
        String netId = request.getNetworkId().trim().toUpperCase(Locale.ROOT);
        AssetContractEntity contract = repository
                .findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(asset.getSymbol(), netId)
                .orElseGet(() -> AssetContractEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .networkId(netId)
                        .build());

        contract.setContractAddress(request.getContractAddress().trim());
        contract.setTokenStandard(request.getTokenStandard().trim().toUpperCase(Locale.ROOT));
        contract.setDecimals(request.getDecimals() != null ? request.getDecimals() : asset.getDecimals());
        contract.setIsVerified(request.getIsVerified() != null ? request.getIsVerified() : true);
        return contract;
    }

    public void applyMetadataUpdates(AssetEntity asset, UpdateMetadataRequest request) {
        if (request.getName() != null) asset.setName(request.getName().trim());
        if (request.getSlug() != null) asset.setSlug(request.getSlug().trim());
        if (request.getCategory() != null) asset.setCategory(request.getCategory().trim());
        if (request.getDescription() != null) asset.setDescription(request.getDescription().trim());
        if (request.getIconUrl() != null) asset.setIconUrl(request.getIconUrl().trim());
        if (request.getWebsiteUrl() != null) asset.setWebsiteUrl(request.getWebsiteUrl().trim());
        if (request.getWhitepaperUrl() != null) asset.setWhitepaperUrl(request.getWhitepaperUrl().trim());
        if (request.getExplorerUrl() != null) asset.setExplorerUrl(request.getExplorerUrl().trim());
        if (request.getProjectStatus() != null) asset.setProjectStatus(request.getProjectStatus().trim().toUpperCase(Locale.ROOT));
        if (request.getCoingeckoId() != null) asset.setCoingeckoId(request.getCoingeckoId().trim());
        if (request.getCoinmarketcapId() != null) asset.setCoinmarketcapId(request.getCoinmarketcapId().trim());
    }
}
