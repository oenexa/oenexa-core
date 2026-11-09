package org.oenexa.asset.controller;

import lombok.RequiredArgsConstructor;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.service.AssetService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/assets", "/api/assets"})
@RequiredArgsConstructor
public class AssetController {

    private final AssetService assetService;

    @GetMapping
    public ResponseEntity<List<AssetResponse>> getAllAssets() {
        return ResponseEntity.ok(assetService.getAllAssets());
    }

    @GetMapping("/active")
    public ResponseEntity<List<AssetResponse>> getActiveAssets() {
        return ResponseEntity.ok(assetService.getActiveTradingAssets());
    }

    @GetMapping("/markets")
    public ResponseEntity<List<AssetResponse>> getMarketOverview() {
        return ResponseEntity.ok(assetService.getMarketOverview());
    }

    @GetMapping("/trending")
    public ResponseEntity<List<AssetResponse>> getTrendingAssets() {
        return ResponseEntity.ok(assetService.getTrendingAssets());
    }

    @GetMapping("/gainers")
    public ResponseEntity<List<AssetResponse>> getTopGainers() {
        return ResponseEntity.ok(assetService.getTopGainers());
    }

    @GetMapping("/losers")
    public ResponseEntity<List<AssetResponse>> getTopLosers() {
        return ResponseEntity.ok(assetService.getTopLosers());
    }

    @GetMapping("/search")
    public ResponseEntity<List<AssetResponse>> searchAssets(@RequestParam(required = false, defaultValue = "") String q) {
        return ResponseEntity.ok(assetService.searchAssets(q));
    }

    @GetMapping("/networks")
    public ResponseEntity<List<BlockchainNetworkResponse>> getAllNetworks() {
        return ResponseEntity.ok(assetService.getAllNetworks());
    }

    @GetMapping("/contracts")
    public ResponseEntity<List<AssetContractResponse>> getAllContracts() {
        return ResponseEntity.ok(assetService.getAllContracts());
    }

    @GetMapping("/market-cap")
    public ResponseEntity<List<AssetResponse>> getAssetsByMarketCap() {
        return ResponseEntity.ok(assetService.getAssetsByMarketCap());
    }

    @GetMapping("/coins")
    public ResponseEntity<List<CoinDetailResponse>> getListedCoins() {
        return ResponseEntity.ok(assetService.getListedCoins());
    }

    @GetMapping("/coins/{symbol}")
    public ResponseEntity<CoinDetailResponse> getCoinDetail(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.getCoinDetail(symbol));
    }

    @GetMapping("/{id:[0-9]+}")
    public ResponseEntity<AssetResponse> getAssetById(@PathVariable Long id) {
        return ResponseEntity.ok(assetService.getAssetById(id));
    }

    @GetMapping("/{symbol:[a-zA-Z0-9_-]+}")
    public ResponseEntity<AssetResponse> getAssetBySymbol(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.getAssetBySymbol(symbol));
    }

    @GetMapping("/{symbol}/networks")
    public ResponseEntity<List<AssetNetworkResponse>> getAssetNetworks(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.getNetworksBySymbol(symbol));
    }

    @GetMapping("/{symbol}/fees")
    public ResponseEntity<List<FeeScheduleResponse>> getAssetFees(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.getFeeSchedulesBySymbol(symbol));
    }

    @PostMapping("/{symbol}/validate-deposit")
    public ResponseEntity<Map<String, Object>> validateDeposit(
            @PathVariable String symbol,
            @RequestParam String blockchain,
            @RequestParam(required = false) BigDecimal amount) {
        assetService.validateDepositSupported(symbol, blockchain, amount);
        return ResponseEntity.ok(Map.of("valid", true, "symbol", symbol.toUpperCase(), "blockchain", blockchain.toUpperCase()));
    }

    @PostMapping("/{symbol}/validate-withdrawal")
    public ResponseEntity<Map<String, Object>> validateWithdrawal(
            @PathVariable String symbol,
            @RequestParam String blockchain,
            @RequestParam(required = false) BigDecimal amount) {
        assetService.validateWithdrawalSupported(symbol, blockchain, amount);
        return ResponseEntity.ok(Map.of("valid", true, "symbol", symbol.toUpperCase(), "blockchain", blockchain.toUpperCase()));
    }
}
