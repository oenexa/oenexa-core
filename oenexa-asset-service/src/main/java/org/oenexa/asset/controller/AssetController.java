package org.oenexa.asset.controller;

import lombok.RequiredArgsConstructor;
import org.oenexa.asset.dto.AssetNetworkResponse;
import org.oenexa.asset.dto.AssetResponse;
import org.oenexa.asset.dto.CoinDetailResponse;
import org.oenexa.asset.dto.FeeScheduleResponse;
import org.oenexa.asset.service.AssetService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/assets")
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

    @GetMapping("/coins")
    public ResponseEntity<List<CoinDetailResponse>> getListedCoins() {
        return ResponseEntity.ok(assetService.getListedCoins());
    }

    @GetMapping("/coins/{symbol}")
    public ResponseEntity<CoinDetailResponse> getCoinDetail(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.getCoinDetail(symbol));
    }

    @GetMapping("/{symbol}")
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
