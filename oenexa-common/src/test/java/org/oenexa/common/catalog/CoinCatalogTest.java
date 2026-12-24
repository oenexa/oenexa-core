package org.oenexa.common.catalog;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CoinCatalog Dynamic JSON Loading BDD Test Suite")
class CoinCatalogTest {

    @Test
    @DisplayName("Given bundled coins-catalog.json, When accessed, Then coin prices, fees, supplies, contracts, and confirmations load dynamically")
    void givenBundledCatalog_whenQueried_thenLoadsAllCoinMetadata() {
        // Given
        var catalog = CoinCatalog.get();

        // When
        var btc = CoinCatalog.findCoin("btc");
        var pricesUsd = CoinCatalog.assetPricesUsdMap();
        var pairPrices = CoinCatalog.pairFallbackPricesMap();
        var fees = CoinCatalog.withdrawalFeesMap();
        var minDeposits = CoinCatalog.minDepositsMap();
        var confirmations = CoinCatalog.networkConfirmationsMap();
        var networkFees = CoinCatalog.networkFees();
        var pairSymbols = CoinCatalog.defaultPairSymbols();
        var circSupplies = CoinCatalog.circulatingSuppliesMap();
        var totalSupplies = CoinCatalog.totalSuppliesMap();
        var evmContracts = CoinCatalog.evmContractsMap();

        // Then
        assertFalse(catalog.coins().isEmpty());
        assertTrue(btc.isPresent());
        assertEquals(0, new BigDecimal("68500.00").compareTo(pricesUsd.get("BTC")));
        assertEquals(0, new BigDecimal("68450.00").compareTo(pairPrices.get("BTC-USDT")));
        assertEquals(0, new BigDecimal("0.00050000").compareTo(fees.get("BTC")));
        assertEquals(0, new BigDecimal("10.00").compareTo(minDeposits.get("USDT")));
        assertEquals(2, confirmations.get("BITCOIN"));
        assertFalse(networkFees.isEmpty());
        assertTrue(pairSymbols.contains("BTC-USDT"));
        assertEquals(0, new BigDecimal("19780000").compareTo(circSupplies.get("BTC")));
        assertEquals(0, new BigDecimal("21000000").compareTo(totalSupplies.get("BTC")));
        assertEquals("USDT", evmContracts.get("0xdac17f958d2ee523a2206206994597c13d831ec7").currency());
        assertTrue(CoinCatalog.findCoin("").isEmpty());
        assertTrue(CoinCatalog.findCoin(null).isEmpty());
    }

    @Test
    @DisplayName("Given an external JSON catalog path, When loaded, Then returns external coin configuration")
    void givenExternalCatalogPath_whenLoaded_thenUsesExternalFile(@TempDir Path tempDir) throws Exception {
        // Given
        Path customJson = tempDir.resolve("custom-coins.json");
        Files.writeString(customJson, """
                {
                  "networkConfirmations": {"OENEXA": 1},
                  "coins": [
                    {
                      "symbol": "ONXC",
                      "name": "OENEXA Coin",
                      "pair": "ONXC-USDT",
                      "priceUsd": 25.00,
                      "pairFallbackPrice": 25.00,
                      "networkFees": [],
                      "evmContracts": []
                    }
                  ]
                }
                """);

        // When
        CoinCatalog.CatalogData loadedFromProp = CoinCatalog.load(customJson.toString(), null, "/coins-catalog.json");
        CoinCatalog.CatalogData loadedFromEnv = CoinCatalog.load(" ", customJson.toString(), "/coins-catalog.json");

        // Then
        assertEquals(1, loadedFromProp.coins().size());
        assertEquals(0, new BigDecimal("25.00").compareTo(loadedFromProp.coins().get(0).priceUsd()));
        assertEquals(1, loadedFromEnv.networkConfirmations().get("OENEXA"));
    }

    @Test
    @DisplayName("Given missing or empty catalog inputs, When loaded, Then fails closed with IllegalStateException")
    void givenInvalidCatalogInputs_whenLoaded_thenFailsClosed(@TempDir Path tempDir) throws Exception {
        // Given
        Path emptyCoins = tempDir.resolve("empty.json");
        Files.writeString(emptyCoins, """
                {"networkConfirmations": {}, "coins": []}
                """);
        Path nullCoins = tempDir.resolve("null-coins.json");
        Files.writeString(nullCoins, """
                {"networkConfirmations": {}}
                """);
        Path nullDoc = tempDir.resolve("null-doc.json");
        Files.writeString(nullDoc, "null");
        Path missingFile = tempDir.resolve("does-not-exist.json");

        // When / Then
        assertThrows(IllegalStateException.class,
                () -> CoinCatalog.load(null, null, "/non-existent-coins.json"));
        assertThrows(IllegalStateException.class,
                () -> CoinCatalog.load(emptyCoins.toString(), null, "/coins-catalog.json"));
        assertThrows(IllegalStateException.class,
                () -> CoinCatalog.load(nullCoins.toString(), null, "/coins-catalog.json"));
        assertThrows(IllegalStateException.class,
                () -> CoinCatalog.load(nullDoc.toString(), null, "/coins-catalog.json"));
        assertThrows(IllegalStateException.class,
                () -> CoinCatalog.load(missingFile.toString(), null, "/coins-catalog.json"));
    }

    @Test
    @DisplayName("Given sparse coin records with null optional sections, When mapped, Then optional fields are skipped safely")
    void givenSparseCoins_whenMapped_thenSkipsNullFields() {
        // Given
        var sparseCoin = new CoinCatalog.CoinSpec(
                "TEST", "Test Coin", "  ", null, BigDecimal.TEN, null, null,
                new CoinCatalog.MarketStatsSpec(BigDecimal.ONE, null, null, null, null, null, null, null, null),
                null, null
        );
        var noPairCoin = new CoinCatalog.CoinSpec(
                "NOPAIR", "No Pair", null, null, null, null, null, null, null, null
        );
        var data = new CoinCatalog.CatalogData(null, java.util.List.of(sparseCoin, noPairCoin));

        // When / Then
        assertTrue(CoinCatalog.assetPricesUsdMap(data).isEmpty());
        assertTrue(CoinCatalog.pairFallbackPricesMap(data).isEmpty());
        assertTrue(CoinCatalog.withdrawalFeesMap(data).isEmpty());
        assertTrue(CoinCatalog.minDepositsMap(data).isEmpty());
        assertTrue(CoinCatalog.networkConfirmationsMap(data).isEmpty());
        assertTrue(CoinCatalog.networkFees(data).isEmpty());
        assertTrue(CoinCatalog.defaultPairSymbols(data).isEmpty());
        assertTrue(CoinCatalog.circulatingSuppliesMap(data).isEmpty());
        assertTrue(CoinCatalog.totalSuppliesMap(data).isEmpty());
        assertTrue(CoinCatalog.evmContractsMap(data).isEmpty());
    }
}
