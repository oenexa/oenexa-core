package org.oenexa.asset.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.service.DynamicAssetListingService.ListedAsset;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DynamicAssetListingService BDD Test Suite")
class DynamicAssetListingServiceTest {

    @Test
    @DisplayName("Given new asset listing, When listed and delisted dynamically, Then updates active registry and validates inputs")
    void givenAsset_whenListedAndDelisted_thenUpdatesRegistry() {
        // Given
        DynamicAssetListingService service = new DynamicAssetListingService();

        // When
        ListedAsset onxc = service.listAsset("onxc", "OENEXA Coin", 9, new BigDecimal("10000000"));
        assertTrue(onxc.active());
        assertEquals("ONXC", onxc.symbol());
        assertEquals(1, service.getActiveAssets().size());

        // Delist
        ListedAsset delisted = service.delistAsset("ONXC");
        assertFalse(delisted.active());
        assertTrue(service.getActiveAssets().isEmpty());

        // Validation
        assertThrows(IllegalArgumentException.class, () -> service.listAsset("", "Name", 8, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.listAsset("BTC", "Bitcoin", 25, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class, () -> service.listAsset("BTC", "Bitcoin", 8, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> service.delistAsset("UNKNOWN"));
        assertThrows(IllegalArgumentException.class, () -> service.delistAsset(" "));
    }
}
