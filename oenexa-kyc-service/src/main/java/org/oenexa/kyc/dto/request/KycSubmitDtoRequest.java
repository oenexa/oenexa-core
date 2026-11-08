package org.oenexa.kyc.dto.request;

import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record KycSubmitDtoRequest(
    String firstName,
    String lastName,
    String fullLegalName,
    LocalDate dateOfBirth,
    String gender,
    String idType,
    String idDocumentNumber,
    String frontImageUrl,
    String backImageUrl,
    String selfieImageUrl,
    String residentialAddress,
    String city,
    String state,
    String postalCode,
    String country,
    String nationality,
    String idNumber,
    String taxId,
    SourceOfFundsType sofType,
    BigDecimal annualIncome,
    String employerName,
    String occupation,
    SourceOfWealthType sowType,
    BigDecimal estimatedNetWorth,
    String wealthDescription,
    String notes
) {
    public KycSubmitDtoRequest(
        String residentialAddress,
        String city,
        String state,
        String postalCode,
        String country,
        String nationality,
        String idNumber,
        String taxId,
        SourceOfFundsType sofType,
        BigDecimal annualIncome,
        String employerName,
        String occupation,
        SourceOfWealthType sowType,
        BigDecimal estimatedNetWorth,
        String wealthDescription,
        String notes
    ) {
        this(
            null, null, null, null, null, null, null, null, null, null,
            residentialAddress, city, state, postalCode, country, nationality,
            idNumber, taxId, sofType, annualIncome, employerName, occupation,
            sowType, estimatedNetWorth, wealthDescription, notes
        );
    }
}
