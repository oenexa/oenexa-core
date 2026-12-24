package org.oenexa.wallet.service.helper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletAssetPolicyHelperTest {

    @Test
    @DisplayName("Given the supported fee schedules, When a network alias is resolved, Then fees stay scoped to the currency and ONXC is absent")
    void limitsFeeSchedulesToSupportedCurrencies() {
        // Given
        var policy = new WalletAssetPolicyHelper();

        // When
        var fees = policy.getAllNetworkFees();
        var ethereum = policy.resolveFeeSchedule("eth", "ethereum");
        var abbreviated = policy.resolveFeeSchedule("eth", "eth");

        // Then
        assertTrue(fees.contains(ethereum));
        assertEquals(ethereum, abbreviated);
        assertEquals("ETHEREUM", ethereum.blockchain());
        assertTrue(policy.getWithdrawalFees("ONXC").isEmpty());
    }

    @Test
    @DisplayName("Given unsupported transaction metadata, When serializing an audit record, Then serialization fails with the underlying cause")
    void rejectsUnserializableMetadata() {
        // Given
        var policy = new WalletAssetPolicyHelper();
        var fields = Map.of("invalid", new Object());

        // When
        var failure = assertThrows(IllegalStateException.class, () -> policy.toJson(fields));

        // Then
        assertNotNull(failure.getCause());
        assertTrue(failure.getMessage().contains("transaction metadata"));
    }
}
