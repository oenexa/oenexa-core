package org.oenexa.kyc.dto.request;

import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;

import java.math.BigDecimal;

public record SubmitKycRequest(
    String additionalInfo,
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
    public SubmitKycRequest(String additionalInfo) {
        this(additionalInfo, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
