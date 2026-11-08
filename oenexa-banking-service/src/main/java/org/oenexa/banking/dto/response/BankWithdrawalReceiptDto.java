package org.oenexa.banking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.banking.entity.BankingRail;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankWithdrawalReceiptDto {

    private String withdrawalId;
    private Long userId;
    private BigDecimal grossAmount;
    private BigDecimal bankingFee;
    private BigDecimal netAmount;
    private String currency;
    private BankingRail bankingRail;
    private String beneficiaryName;
    private String beneficiaryIdentifier;
    private String beneficiaryBankName;
    private String endToEndId;
    private String uetr;
    private String status;
    private String estimatedSettlement;
    private LocalDateTime timestamp;
}
