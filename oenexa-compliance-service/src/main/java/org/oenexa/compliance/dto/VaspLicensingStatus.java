package org.oenexa.compliance.dto;

public enum VaspLicensingStatus {
    LICENSED("Fully authorized and licensed VASP/CASP under FATF-compliant regulator"),
    PROVISIONAL("Provisional regulatory sandbox or pending formal license"),
    UNLICENSED("Unlicensed or unregistered crypto entity"),
    SANCTIONED("Entity or jurisdiction designated under international sanctions list");

    private final String description;

    VaspLicensingStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
