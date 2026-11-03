package org.oenexa.banking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.banking.entity.TransferEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferResponse {

    private Long id;
    private String uuid;
    private Long userId;
    private Long bankAccountId;
    private Long beneficiaryId;
    private BigDecimal amount;
    private String currency;
    private TransferEntity.TransferDirection direction;
    private TransferEntity.TransferStatus status;
    private String reference;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
