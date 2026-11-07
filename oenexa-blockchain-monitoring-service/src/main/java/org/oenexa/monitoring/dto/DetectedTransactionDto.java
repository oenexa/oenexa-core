package org.oenexa.monitoring.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetectedTransactionDto {
    private String txHash;
    private String blockchain;
    private String currency;
    private BigDecimal amount;
    private String senderAddress;
    private String destinationAddress;
    private String memoTag;
    private Long blockNumber;
    private String blockHash;
    private boolean isSuccess;
    private String failureReason;
}
