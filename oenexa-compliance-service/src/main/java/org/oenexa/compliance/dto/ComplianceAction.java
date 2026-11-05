package org.oenexa.compliance.dto;

public enum ComplianceAction {
    ALLOW("Permit transaction to execute immediately"),
    REVIEW("Hold for manual compliance analyst review"),
    FREEZE_DEPOSIT("Freeze incoming on-chain funds pending law enforcement / source of funds"),
    BLOCK_WITHDRAWAL("Refuse transfer and block counterparty wallet");

    private final String description;

    ComplianceAction(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
