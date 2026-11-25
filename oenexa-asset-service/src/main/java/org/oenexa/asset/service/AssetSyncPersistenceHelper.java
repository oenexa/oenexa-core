package org.oenexa.asset.service;

import lombok.RequiredArgsConstructor;
import org.oenexa.asset.entity.*;
import org.oenexa.asset.repository.*;
import org.oenexa.asset.service.AssetMasterCatalog.ContractSpec;
import org.oenexa.asset.service.AssetMasterCatalog.DiscoveredCoinDefinition;
import org.oenexa.asset.service.AssetMasterCatalog.ListingSpec;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Persists discovered asset definitions, networks, contracts, supply, listings, and wallet flags idempotently.
 */
@Component
@RequiredArgsConstructor
public class AssetSyncPersistenceHelper {

    private final AssetRepository assetRepository;
    private final BlockchainNetworkRepository networkRepository;
    private final AssetNetworkRepository assetNetworkRepository;
    private final AssetContractRepository contractRepository;
    private final AssetSupplyRepository supplyRepository;
    private final AssetExchangeListingRepository listingRepository;
    private final AssetWalletSupportRepository walletSupportRepository;
    private final AssetProjectDetailsRepository projectDetailsRepository;
    private final AssetTagRepository tagRepository;

    public void validateBlockchainSpecs(List<ContractSpec> contracts) {
        for (ContractSpec c : contracts) {
            String net = c.networkId().toUpperCase(Locale.ROOT);
            if (networkRepository.findByNetworkIdIgnoreCase(net).isEmpty()) {
                networkRepository.save(BlockchainNetworkEntity.builder()
                        .networkId(net)
                        .networkName(net + " Network")
                        .blockchainType(c.standard())
                        .nativeAsset("UTXO".equals(c.standard()) ? "BTC" : "ETH")
                        .confirmationCount(12)
                        .isActive(true)
                        .build());
            }
        }
    }

    public AssetEntity storeMetadata(DiscoveredCoinDefinition def, String cleanSymbol) {
        AssetEntity asset = assetRepository.findBySymbolIgnoreCase(cleanSymbol).orElseGet(() ->
                AssetEntity.builder()
                        .symbol(cleanSymbol)
                        .name(def.name())
                        .decimals(def.decimals())
                        .isBaseQuote("USDT".equals(cleanSymbol) || "USDC".equals(cleanSymbol))
                        .build()
        );

        asset.setName(def.name());
        asset.setSlug(def.slug());
        asset.setCategory(def.category());
        asset.setIconUrl(def.iconUrl());
        asset.setWebsiteUrl(def.websiteUrl());
        asset.setWhitepaperUrl(def.whitepaperUrl());
        asset.setExplorerUrl(def.explorerUrl());
        asset.setLaunchDate(def.launchDate());
        asset.setDescription(def.description());
        asset.setCoingeckoId(def.coingeckoId());
        asset.setCoinmarketcapId(def.cmcId());
        asset.setProjectStatus("ACTIVE");

        AssetEntity savedAsset = assetRepository.save(asset);

        AssetProjectDetailsEntity details = projectDetailsRepository.findBySymbolIgnoreCase(cleanSymbol).orElseGet(() ->
                AssetProjectDetailsEntity.builder().symbol(cleanSymbol).build()
        );
        details.setAssetId(savedAsset.getId());
        details.setWhitepaperUrl(def.whitepaperUrl());
        details.setExplorerUrl(def.explorerUrl());
        details.setGithubUrl(def.websiteUrl());
        details.setConsensusMechanism(def.category().contains("Layer 1") ? "PoS/PoW" : "Smart Contract");
        details.setHashingAlgorithm("Standard");
        projectDetailsRepository.save(details);

        for (String tag : def.tags()) {
            if (!tagRepository.existsBySymbolIgnoreCaseAndTagNameIgnoreCase(cleanSymbol, tag)) {
                tagRepository.save(AssetTagEntity.builder()
                        .assetId(savedAsset.getId())
                        .symbol(cleanSymbol)
                        .tagName(tag)
                        .category(def.category())
                        .build());
            }
        }

        return savedAsset;
    }

    public int storeContractAddresses(AssetEntity asset, List<ContractSpec> contracts) {
        int count = 0;
        for (ContractSpec c : contracts) {
            String net = c.networkId().toUpperCase(Locale.ROOT);
            if (contractRepository.findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(asset.getSymbol(), net).isEmpty()) {
                contractRepository.save(AssetContractEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .networkId(net)
                        .contractAddress(c.address())
                        .tokenStandard(c.standard())
                        .decimals(c.decimals())
                        .isVerified(true)
                        .build());
                count++;
            }

            if (assetNetworkRepository.findByAssetIdAndBlockchainIgnoreCase(asset.getId(), net).isEmpty()) {
                boolean isUtxo = "UTXO".equals(c.standard());
                assetNetworkRepository.save(AssetNetworkEntity.builder()
                        .assetId(asset.getId())
                        .blockchain(net)
                        .networkName(net + " Network")
                        .contractAddress(c.address())
                        .decimals(c.decimals())
                        .minDeposit(isUtxo ? new BigDecimal("0.0001") : new BigDecimal("0.01"))
                        .minWithdrawal(isUtxo ? new BigDecimal("0.0005") : new BigDecimal("0.01"))
                        .withdrawalFee(isUtxo ? new BigDecimal("0.0002") : new BigDecimal("0.005"))
                        .confirmationCount(12)
                        .memoRequired("XRP".equalsIgnoreCase(asset.getSymbol()))
                        .depositStatus(AssetStatus.ENABLED)
                        .withdrawalStatus(AssetStatus.ENABLED)
                        .build());
            }
        }
        return count;
    }

    public void storeSupplyInformation(AssetEntity asset, DiscoveredCoinDefinition def) {
        AssetSupplyEntity supply = supplyRepository.findBySymbolIgnoreCase(asset.getSymbol()).orElseGet(() ->
                AssetSupplyEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .build()
        );

        supply.setTotalSupply(def.totalSupply());
        supply.setCirculatingSupply(def.circulatingSupply());
        supply.setMaxSupply(def.maxSupply());
        supply.setBurnedSupply(BigDecimal.ZERO);
        supply.setLockedSupply(def.totalSupply() != null && def.circulatingSupply() != null
                ? def.totalSupply().subtract(def.circulatingSupply()).max(BigDecimal.ZERO)
                : BigDecimal.ZERO);
        supply.setTreasurySupply(BigDecimal.ZERO);
        supplyRepository.save(supply);
    }

    public int storeExchangeListings(AssetEntity asset, List<ListingSpec> listings) {
        int count = 0;
        for (ListingSpec l : listings) {
            if (listingRepository.findBySymbolIgnoreCaseAndExchangeNameIgnoreCase(asset.getSymbol(), l.exchange()).isEmpty()) {
                listingRepository.save(AssetExchangeListingEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .exchangeName(l.exchange())
                        .tradingPair(l.pair())
                        .listingDate("2024-01-01")
                        .liquidityScore(l.liquidity())
                        .volumeScore(l.volume())
                        .status("ACTIVE")
                        .build());
                count++;
            }
        }
        return count;
    }

    public void enableWalletSupport(AssetEntity asset, List<ContractSpec> contracts) {
        for (ContractSpec c : contracts) {
            String net = c.networkId().toUpperCase(Locale.ROOT);
            if (walletSupportRepository.findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(asset.getSymbol(), net).isEmpty()) {
                walletSupportRepository.save(AssetWalletSupportEntity.builder()
                        .assetId(asset.getId())
                        .symbol(asset.getSymbol())
                        .networkId(net)
                        .depositEnabled(true)
                        .withdrawalEnabled(true)
                        .tradingEnabled(true)
                        .memoRequired("XRP".equalsIgnoreCase(asset.getSymbol()))
                        .minConfirmations(net.contains("BITCOIN") ? 2 : 12)
                        .withdrawalFee("BTC".equals(asset.getSymbol()) ? new BigDecimal("0.0005") : new BigDecimal("1.0"))
                        .build());
            }
        }
    }

    public void enableTradingSupport(AssetEntity asset) {
        asset.setTradingStatus(AssetStatus.ENABLED);
        asset.setDepositStatus(AssetStatus.ENABLED);
        asset.setWithdrawalStatus(AssetStatus.ENABLED);
        assetRepository.save(asset);
    }
}
