package org.oenexa.compliance.dto;

public enum TravelRuleProtocol {
    TRISA("Travel Rule Information Sharing Architecture (TRISA)"),
    NOTABENE("Notabene VASP Network Protocol"),
    SYGNA("Sygna Bridge InterVASP Protocol"),
    OPEN_VASPA("OpenVASP Messaging Protocol"),
    OENEXA_DIRECT("Oenexa Direct Cryptographic Peer-to-Peer Protocol");

    private final String description;

    TravelRuleProtocol(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
