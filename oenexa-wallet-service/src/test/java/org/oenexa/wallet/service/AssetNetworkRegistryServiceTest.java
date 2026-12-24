package org.oenexa.wallet.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.wallet.entity.SupportedAssetNetworkEntity;
import org.oenexa.wallet.util.AddressFormat;
import org.oenexa.wallet.util.CryptoAddressGenerator;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AssetNetworkRegistryService Database-Backed Token Registry Tests")
class AssetNetworkRegistryServiceTest {

    private AssetNetworkRegistryService service;

    @AfterEach
    void tearDown() {
        if (service != null) {
            service.destroy();
        }
    }

    @Test
    @DisplayName("Given conflicting registry formats, When native aliases resolve, Then no EVM entry can override the native proof requirement")
    void preventsRegistryDowngradesOfNativeNetworks() {
        // Given
        List<SupportedAssetNetworkEntity> rows = List.of(
                row("ETH", "ETHEREUM"), row("OTHER", "OENEXA"), row("ONXC", "ONXC"));
        service = new AssetNetworkRegistryService(() -> rows);
        service.init();

        // When
        AddressFormat viaCurrency = AddressFormat.resolve(" onxc ", "ethereum");
        AddressFormat viaChain = AddressFormat.resolve("OTHER", " oenexa ");
        AddressFormat viaPair = AddressFormat.resolve("ONXC", "ONXC");

        // Then
        assertEquals(AddressFormat.OENEXA_PQC, viaCurrency);
        assertEquals(AddressFormat.OENEXA_PQC, viaChain);
        assertEquals(AddressFormat.OENEXA_PQC, viaPair);
        assertThrows(IllegalStateException.class, () -> CryptoAddressGenerator.generateAddress(42L, "ONXC", "ETHEREUM"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x" + "0".repeat(40), "OENEXA"));
        assertEquals(AddressFormat.DEFAULT_FORMAT_KEY, AddressFormat.resolve("ETH", "ETHEREUM").key());
    }

    @Test
    @DisplayName("Given partial registry rows, When a refresh fails, Then the previous currency and chain lookups are retained")
    void retainsRegistryDuringRefreshFailure() {
        // Given
        var failRefresh = new AtomicBoolean();
        var complete = row("ALPHA", "ALPHANET");
        var currencyOnly = row("BETA", " ");
        currencyOnly.setNativePqc(true);
        var networkOnly = row(" ", "GAMMANET");
        networkOnly.setRequiresTag(true);
        service = new AssetNetworkRegistryService(() -> {
            if (failRefresh.get()) {
                throw new IllegalStateException("Registry temporarily unavailable");
            }
            return List.of(complete, currencyOnly, networkOnly);
        });
        service.refresh();

        // When
        failRefresh.set(true);
        service.refresh();

        // Then
        assertEquals(List.of(complete), service.listEnabled());
        assertEquals(AddressFormat.PQC_FORMAT_KEY, service.findFormatKey(" beta ", null).orElseThrow());
        assertEquals(AddressFormat.DEFAULT_FORMAT_KEY, service.findFormatKey(null, "gammanet").orElseThrow());
        assertTrue(service.findRequiresTag("gammanet").orElseThrow());
        assertTrue(service.findRequiresTag(null).isEmpty());
        assertTrue(service.findFormatKey("missing", null).isEmpty());
    }

    private static SupportedAssetNetworkEntity row(String currency, String chain) {
        var entry = new SupportedAssetNetworkEntity();
        entry.setCurrencyCode(currency);
        entry.setBlockchainCode(chain);
        entry.setAddressFormat(AddressFormat.DEFAULT_FORMAT_KEY);
        return entry;
    }

    @Test
    @DisplayName("Given custom Cosmos and native tokens, When database rules resolve, Then tag and proof policies follow each network")
    void resolvesCustomDatabaseTokenAndTagPolicyWithoutHardcodedJavaRules() {
        // Given
        SupportedAssetNetworkEntity customCosmosToken = new SupportedAssetNetworkEntity();
        customCosmosToken.setCurrencyCode("OEXG");
        customCosmosToken.setBlockchainCode("CUSTOM_COSMOS_L1");
        customCosmosToken.setDisplayName("OENEXA Governance (Custom Cosmos)");
        customCosmosToken.setAddressFormat("COSMOS");
        customCosmosToken.setRequiresTag(true);
        customCosmosToken.setNativePqc(false);
        customCosmosToken.setEnabled(true);

        SupportedAssetNetworkEntity customPqcToken = new SupportedAssetNetworkEntity();
        customPqcToken.setCurrencyCode("PQCT");
        customPqcToken.setBlockchainCode("QUANTUM_NET");
        customPqcToken.setDisplayName("Quantum Token");
        customPqcToken.setAddressFormat(AddressFormat.PQC_FORMAT_KEY);
        customPqcToken.setRequiresTag(false);
        customPqcToken.setNativePqc(true);
        customPqcToken.setEnabled(true);

        List<SupportedAssetNetworkEntity> rows = List.of(customCosmosToken, customPqcToken);
        service = new AssetNetworkRegistryService(() -> rows);

        // When
        service.init();

        // Then
        assertEquals(AddressFormat.of("COSMOS"), AddressFormat.resolve("OEXG", "CUSTOM_COSMOS_L1"));
        assertTrue(AddressFormat.requiresAddressTag("CUSTOM_COSMOS_L1"));

        String generated = CryptoAddressGenerator.generateAddress(42L, "OEXG", "CUSTOM_COSMOS_L1");
        assertTrue(generated.startsWith("cosmos1"));
        assertTrue(CryptoAddressGenerator.isValidAddress(generated, "CUSTOM_COSMOS_L1"));
        assertNotNull(CryptoAddressGenerator.generateAddressTag(42L, "CUSTOM_COSMOS_L1"));

        assertTrue(CryptoAddressGenerator.isOenexaNativeNetwork("PQCT", "QUANTUM_NET"));
        assertThrows(IllegalStateException.class, () ->
                CryptoAddressGenerator.generateAddress(42L, "PQCT", "QUANTUM_NET"));
    }

}
