package org.oenexa.withdrawal.service;

import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Mirrors the reserved native aliases in the wallet address catalog, independent of fee configuration. */
enum NativeWithdrawalPolicy {
    REQUEST, APPROVAL, CUSTODY, BROADCAST;

    private static final Logger log = LoggerFactory.getLogger(NativeWithdrawalPolicy.class);

    void requireSupported(String asset, String network) {
        if (NativeSettlementPolicy.isHeld(asset, network)) {
            throw rejection();
        }
    }

    void requireSupportedNetwork(String network) {
        if (NativeSettlementPolicy.isNativeNetwork(network)) {
            throw rejection();
        }
    }

    ResponseStatusException rejection() {
        log.warn("event=PQC_NATIVE_WITHDRAWAL_REJECTED stage={} reason=native_settlement_unavailable", name());
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Native ONXC withdrawals are unavailable pending verified settlement");
    }
}
