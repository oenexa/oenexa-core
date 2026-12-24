package org.oenexa.wallet.service;

import org.oenexa.common.exception.BusinessException;
import org.oenexa.wallet.util.CryptoAddressGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

/** A wallet proof alone cannot establish regulatory approval or on-chain settlement. */
enum WalletSettlementPolicy {
    DEPOSIT_ADDRESS, DEPOSIT, WITHDRAWAL, CUSTODY_SWEEP;

    private static final Logger log = LoggerFactory.getLogger(WalletSettlementPolicy.class);
    private static final String NATIVE_UNAVAILABLE =
            "Native ONXC operations remain unavailable pending integration of ML-DSA-65 ownership proofs, "
                    + "compliance approval and verified on-chain settlement.";

    void requireSupportedNetwork(String currency, String blockchain) {
        if (CryptoAddressGenerator.isOenexaNativeNetwork(currency, blockchain)) {
            log.warn("event=PQC_NATIVE_OPERATION_REJECTED operation={} reason=native_settlement_unavailable", name());
            throw new BusinessException(NATIVE_UNAVAILABLE, HttpStatus.BAD_REQUEST);
        }
    }
}
