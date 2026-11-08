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
public class BankDepositReceiptDto {

    private String depositId;
    private Long userId;
    private BigDecimal amount;
    private String currency;
    private BankingRail bankingRail;
    private String paymentReference;
    private String senderLegalName;
    private String bankTransactionReference;
    private String status;
    private LocalDateTime creditedAt;
    private Long ledgerEntryId;
}
