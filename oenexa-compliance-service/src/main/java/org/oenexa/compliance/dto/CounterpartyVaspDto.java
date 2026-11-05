package org.oenexa.compliance.dto;

public record CounterpartyVaspDto(
        String vaspId,
        String name,
        String legalName,
        String lei,
        String jurisdictionCountry,
        VaspLicensingStatus licensingStatus,
        int complianceScore,
        TravelRuleProtocol travelRuleProtocol,
        boolean isSanctioned,
        String apiEndpoint
) {}
