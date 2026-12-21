package org.oenexa.wallet.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.wallet.entity.SupportedAssetNetworkEntity;
import org.oenexa.wallet.repository.SupportedAssetNetworkRepository;
import org.oenexa.wallet.util.AddressFormat;
import org.oenexa.wallet.util.CryptoAddressGenerator;

import java.lang.reflect.Proxy;
import java.util.List;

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
    void resolvesCustomDatabaseTokenAndTagPolicyWithoutHardcodedJavaRules() {
        SupportedAssetNetworkEntity customCosmosToken = new SupportedAssetNetworkEntity();
        customCosmosToken.setCurrencyCode("OEXG");
        customCosmosToken.setBlockchainCode("CUSTOM_COSMOS_L1");
        customCosmosToken.setDisplayName("OENEXA Governance (Custom Cosmos)");
        customCosmosToken.setAddressFormat(AddressFormat.COSMOS);
        customCosmosToken.setRequiresTag(true);
        customCosmosToken.setNativePqc(false);
        customCosmosToken.setEnabled(true);

        SupportedAssetNetworkEntity customPqcToken = new SupportedAssetNetworkEntity();
        customPqcToken.setCurrencyCode("PQCT");
        customPqcToken.setBlockchainCode("QUANTUM_NET");
        customPqcToken.setDisplayName("Quantum Token");
        customPqcToken.setAddressFormat(AddressFormat.OENEXA_PQC);
        customPqcToken.setRequiresTag(false);
        customPqcToken.setNativePqc(true);
        customPqcToken.setEnabled(true);

        List<SupportedAssetNetworkEntity> rows = List.of(customCosmosToken, customPqcToken);
        SupportedAssetNetworkRepository repo = (SupportedAssetNetworkRepository) Proxy.newProxyInstance(
                SupportedAssetNetworkRepository.class.getClassLoader(),
                new Class<?>[]{SupportedAssetNetworkRepository.class},
                (proxy, method, args) -> {
                    if ("findByEnabledTrue".equals(method.getName())) {
                        return rows;
                    }
                    throw new UnsupportedOperationException(method.getName());
                }
        );

        service = new AssetNetworkRegistryService(repo);
        service.init();

        assertEquals(AddressFormat.COSMOS, AddressFormat.resolve("OEXG", "CUSTOM_COSMOS_L1"));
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
