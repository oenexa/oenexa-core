package org.oenexa.asset.service;

import lombok.RequiredArgsConstructor;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.*;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.NetworkNotFoundException;
import org.oenexa.asset.repository.*;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Batch-enriches asset responses to eliminate N+1 database queries.
 */
@Component
@RequiredArgsConstructor
public class AssetQueryHelper {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final AssetContractRepository contractRepository;
    private final AssetSupplyRepository supplyRepository;
    private final AssetExchangeListingRepository listingRepository;
    private final AssetWalletSupportRepository walletSupportRepository;
    private final CoinMarketDataService marketDataService;
    private final AssetResponseMapper responseMapper;

    public AssetEntity findAssetOrThrow(String symbol) {
        return assetRepository.findBySymbolIgnoreCase(symbol.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with symbol: " + symbol));
    }

    public AssetNetworkEntity findNetworkOrThrow(Long assetId, String blockchain) {
        return networkRepository.findByAssetIdAndBlockchainIgnoreCase(assetId, blockchain.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new NetworkNotFoundException("Network " + blockchain + " not found for asset id: " + assetId));
    }

    public AssetResponse mapAssetWithDetails(AssetEntity asset) {
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToNetworkResponse)
                .toList();
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(responseMapper::mapToFeeResponse)
                .toList();

        AssetResponse response = responseMapper.mapToAssetResponse(asset, networks, fees);
        response.setContracts(contractRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(responseMapper::mapToContractResponse)
                .toList());
        supplyRepository.findBySymbolIgnoreCase(asset.getSymbol())
                .map(responseMapper::mapToSupplyResponse)
                .ifPresent(response::setSupply);
        response.setMarketStats(marketDataService.getMarketStats(asset.getSymbol()));
        response.setExchangeListings(listingRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(responseMapper::mapToListingResponse)
                .toList());
        response.setWalletSupport(walletSupportRepository.findBySymbolIgnoreCase(asset.getSymbol()).stream()
                .map(responseMapper::mapToWalletSupportResponse)
                .toList());
        return response;
    }

    public List<AssetResponse> mapAssetsWithDetailsBatch(List<AssetEntity> assets) {
        if (assets.isEmpty()) {
            return List.of();
        }

        Map<Long, List<AssetNetworkResponse>> networksByAsset = groupNetworksByAssetId();
        Map<Long, List<FeeScheduleResponse>> feesByAsset = groupFeesByAssetId();
        Map<String, List<AssetContractResponse>> contractsBySymbol = contractRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        c -> upper(c.getSymbol()),
                        Collectors.mapping(responseMapper::mapToContractResponse, Collectors.toList())
                ));
        Map<String, AssetSupplyResponse> supplyBySymbol = supplyRepository.findAll().stream()
                .collect(Collectors.toMap(
                        s -> upper(s.getSymbol()),
                        responseMapper::mapToSupplyResponse,
                        (first, second) -> first
                ));
        Map<String, List<ExchangeListingResponse>> listingsBySymbol = listingRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        l -> upper(l.getSymbol()),
                        Collectors.mapping(responseMapper::mapToListingResponse, Collectors.toList())
                ));
        Map<String, List<AssetWalletSupportResponse>> walletBySymbol = walletSupportRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        w -> upper(w.getSymbol()),
                        Collectors.mapping(responseMapper::mapToWalletSupportResponse, Collectors.toList())
                ));

        return assets.stream().map(asset -> {
            String sym = upper(asset.getSymbol());
            AssetResponse res = responseMapper.mapToAssetResponse(
                    asset,
                    networksByAsset.getOrDefault(asset.getId(), List.of()),
                    feesByAsset.getOrDefault(asset.getId(), List.of())
            );
            res.setContracts(contractsBySymbol.getOrDefault(sym, List.of()));
            res.setSupply(supplyBySymbol.get(sym));
            res.setMarketStats(marketDataService.getMarketStats(asset.getSymbol()));
            res.setExchangeListings(listingsBySymbol.getOrDefault(sym, List.of()));
            res.setWalletSupport(walletBySymbol.getOrDefault(sym, List.of()));
            return res;
        }).toList();
    }

    public List<CoinDetailResponse> mapCoinDetailsBatch(List<AssetEntity> assets) {
        if (assets.isEmpty()) {
            return List.of();
        }
        Map<Long, List<AssetNetworkResponse>> networksByAsset = groupNetworksByAssetId();
        Map<Long, List<FeeScheduleResponse>> feesByAsset = groupFeesByAssetId();

        return assets.stream()
                .map(asset -> responseMapper.mapToCoinDetailResponse(
                        asset,
                        networksByAsset.getOrDefault(asset.getId(), List.of()),
                        feesByAsset.getOrDefault(asset.getId(), List.of()),
                        marketDataService.getMarketStats(asset.getSymbol())
                ))
                .toList();
    }

    private Map<Long, List<AssetNetworkResponse>> groupNetworksByAssetId() {
        return networkRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        AssetNetworkEntity::getAssetId,
                        Collectors.mapping(responseMapper::mapToNetworkResponse, Collectors.toList())
                ));
    }

    private Map<Long, List<FeeScheduleResponse>> groupFeesByAssetId() {
        return feeRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        FeeScheduleEntity::getAssetId,
                        Collectors.mapping(responseMapper::mapToFeeResponse, Collectors.toList())
                ));
    }

    private String upper(String value) {
        return value == null ? "" : value.toUpperCase(Locale.ROOT);
    }
}
