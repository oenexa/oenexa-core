package org.oenexa.compliance.dto;

public enum TravelRuleStatus {
    INITIATED("Travel rule transfer initiated, counterparty lookup pending"),
    VASP_VERIFIED("Counterparty VASP verified as licensed and non-sanctioned"),
    PAYLOAD_EXCHANGED("IVMS 101 payload cryptographically dispatched to counterparty"),
    ACCEPTED("Counterparty VASP accepted originator/beneficiary compliance payload"),
    REJECTED("Travel rule transfer rejected by compliance policy or counterparty"),
    COMPLETED("Travel rule transfer executed on-chain and settled");

    private final String description;

    TravelRuleStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
