package org.oenexa.compliance.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EvidenceType {
    ID_DOCUMENT("Government-issued identity document"),
    PROOF_OF_ADDRESS("Proof of address utility bill or bank record"),
    BANK_STATEMENT("Bank account transaction statement"),
    BLOCKCHAIN_TRANSACTION_RECEIPT("On-chain explorer transaction receipt"),
    TRANSACTION_LOG("System financial transaction log"),
    CHAT_TRANSCRIPT("Customer support or OTC trading communication transcript"),
    POLICE_REPORT("Law enforcement subpoena or police report"),
    SANCTION_MATCH_EXPORT("Watchlist screening match evidence export"),
    INTERNAL_MEMO("Compliance officer analysis memo"),
    OTHER("Supporting auxiliary investigation evidence");

    private final String description;
}
