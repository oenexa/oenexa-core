package org.oenexa.compliance.dto;

import java.util.List;

public record CorporateTreeSummaryDto(
    String businessId,
    String legalName,
    String jurisdiction,
    int totalHoldingTiers,
    int totalShareholders,
    int totalOfficers,
    boolean circularOwnershipDetected,
    List<UboResolutionDto> identifiedUbos,
    List<CorporateOfficerDto> officers,
    List<CorporateShareholderDto> directShareholders
) {}
