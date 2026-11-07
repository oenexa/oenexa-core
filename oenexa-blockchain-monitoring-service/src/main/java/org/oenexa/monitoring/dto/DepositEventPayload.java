package org.oenexa.monitoring.dto;

import lombok.*;
import org.oenexa.monitoring.entity.DepositStatus;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepositEventPayload {
    private String depositId;
    private String txHash;
    private String blockchain;
    private String currency;
    private BigDecimal amount;
    private String senderAddress;
    private String destinationAddress;
    private String memoTag;
    private Long userId;
    private Long walletId;
    private Long blockNumber;
    private Integer confirmationCount;
    private Integer requiredConfirmations;
    private DepositStatus status;
    private Instant timestamp;
}
