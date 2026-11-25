package org.oenexa.securitysvc.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudAlertResponse {
    private String id;
    private String uuid;
    private String userId;
    private String transactionId;
    private BigDecimal fraudScore;
    private String riskLevel;
    private String status;
    private String reason;
    private LocalDateTime evaluatedAt;
}
