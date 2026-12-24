package org.oenexa.withdrawal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Set;

/** Mirrors the reserved native aliases in the wallet address catalog, independent of fee configuration. */
enum NativeWithdrawalPolicy {
    REQUEST, APPROVAL, CUSTODY;

    private static final Logger log = LoggerFactory.getLogger(NativeWithdrawalPolicy.class);
    private static final Set<String> NETWORKS = Set.of("ONXC", "OENEXA", "OENEXA_PQC", "OENEXA_SHIELDED");

    void requireSupported(String asset, String network) {
        if ("ONXC".equalsIgnoreCase(asset.trim())) {
            reject();
        }
        requireSupportedNetwork(network);
    }

    void requireSupportedNetwork(String network) {
        if (NETWORKS.contains(network.trim().toUpperCase(Locale.ROOT))) {
            reject();
        }
    }

    private void reject() {
        log.warn("event=PQC_NATIVE_WITHDRAWAL_REJECTED stage={} reason=native_settlement_unavailable", name());
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Native ONXC withdrawals are unavailable pending verified settlement");
    }
}
