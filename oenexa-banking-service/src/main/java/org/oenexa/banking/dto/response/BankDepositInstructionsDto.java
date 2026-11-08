package org.oenexa.banking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.banking.entity.BankingRail;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankDepositInstructionsDto {

    private String currency;
    private BankingRail bankingRail;
    private String bankName;
    private String bankAddress;
    private String beneficiaryName;
    private String iban;
    private String bicSwift;
    private String routingNumber;
    private String accountNumber;
    private String sortCode;
    private String paymentReference;
    private String settlementTime;
    private BigDecimal minDeposit;
    private BigDecimal depositFee;
    private List<String> instructions;
}
