package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NativeSettlementPolicyTest {
    @ParameterizedTest
    @CsvSource({"' onxc ',ETHEREUM,true", "BTC,ONXC,true", "USDT,' oenexa ',true",
            "ETH,OENEXA_PQC,true", ",oenexa_shielded,true", "BTC,BITCOIN,false",
            "ETH,,false", "ONXC_TEST,OENEXA_TEST,false", ",,false"})
    @DisplayName("Given an asset and network, When checking the settlement hold, Then either reserved identifier is sufficient")
    void identifiesNativeSettlement(String asset, String network, boolean expected) {
        // Given the asset and network from the routing table above
        // When
        boolean actual = NativeSettlementPolicy.isHeld(asset, network);
        // Then
        assertEquals(expected, actual);
    }
}
