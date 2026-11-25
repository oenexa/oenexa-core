package org.oenexa.asset.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.service.AssetService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/assets")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAssetController {

    private final AssetService assetService;

    @PostMapping
    public ResponseEntity<AssetResponse> createAsset(@Valid @RequestBody CreateAssetRequest request) {
        AssetResponse response = assetService.createAsset(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{symbol}/enable")
    public ResponseEntity<AssetResponse> enableAsset(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.enableAsset(symbol));
    }

    @PatchMapping("/{symbol}/disable")
    public ResponseEntity<AssetResponse> disableAsset(@PathVariable String symbol) {
        return ResponseEntity.ok(assetService.disableAsset(symbol));
    }

    @PutMapping("/{symbol}/contracts")
    public ResponseEntity<AssetContractResponse> updateContract(
            @PathVariable String symbol,
            @Valid @RequestBody UpdateContractRequest request) {
        return ResponseEntity.ok(assetService.updateContract(symbol, request));
    }

    @PutMapping("/{symbol}/metadata")
    public ResponseEntity<AssetResponse> updateMetadata(
            @PathVariable String symbol,
            @RequestBody UpdateMetadataRequest request) {
        return ResponseEntity.ok(assetService.updateMetadata(symbol, request));
    }

    @PostMapping("/{symbol}/networks")
    public ResponseEntity<AssetNetworkResponse> configureNetwork(
            @PathVariable String symbol,
            @Valid @RequestBody ConfigureNetworkRequest request) {
        AssetNetworkResponse response = assetService.configureNetwork(symbol, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{symbol}/fees")
    public ResponseEntity<FeeScheduleResponse> configureFees(
            @PathVariable String symbol,
            @Valid @RequestBody ConfigureFeesRequest request) {
        FeeScheduleResponse response = assetService.configureFees(symbol, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{symbol}/deposit")
    public ResponseEntity<AssetResponse> setDepositStatus(
            @PathVariable String symbol,
            @RequestParam AssetStatus status) {
        AssetResponse response = assetService.setDepositStatus(symbol, status);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{symbol}/withdrawal")
    public ResponseEntity<AssetResponse> setWithdrawalStatus(
            @PathVariable String symbol,
            @RequestParam AssetStatus status) {
        AssetResponse response = assetService.setWithdrawalStatus(symbol, status);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{symbol}/trading")
    public ResponseEntity<AssetResponse> setTradingStatus(
            @PathVariable String symbol,
            @RequestParam AssetStatus status) {
        AssetResponse response = assetService.setTradingStatus(symbol, status);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{symbol}/networks/{blockchain}/deposit")
    public ResponseEntity<AssetNetworkResponse> setNetworkDepositStatus(
            @PathVariable String symbol,
            @PathVariable String blockchain,
            @RequestParam AssetStatus status) {
        AssetNetworkResponse response = assetService.setNetworkDepositStatus(symbol, blockchain, status);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{symbol}/networks/{blockchain}/withdrawal")
    public ResponseEntity<AssetNetworkResponse> setNetworkWithdrawalStatus(
            @PathVariable String symbol,
            @PathVariable String blockchain,
            @RequestParam AssetStatus status) {
        AssetNetworkResponse response = assetService.setNetworkWithdrawalStatus(symbol, blockchain, status);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/listings")
    public ResponseEntity<List<ExchangeListingResponse>> getExchangeListings(@RequestParam(required = false, defaultValue = "BTC") String symbol) {
        return ResponseEntity.ok(assetService.getExchangeListings(symbol));
    }

    @GetMapping("/stats")
    public ResponseEntity<AssetPlatformStatsResponse> getPlatformAssetStats() {
        return ResponseEntity.ok(assetService.getPlatformAssetStats());
    }

    @PostMapping("/import/sync")
    public ResponseEntity<AssetDiscoverySummary> triggerImportSync() {
        return ResponseEntity.ok(assetService.triggerDiscoverySync());
    }
}
