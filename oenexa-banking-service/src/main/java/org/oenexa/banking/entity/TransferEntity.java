package org.oenexa.banking.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "transfers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bank_account_id", nullable = false)
    private Long bankAccountId;

    @Column(name = "beneficiary_id", nullable = false)
    private Long beneficiaryId;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 20)
    private TransferDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TransferStatus status;

    @Column(name = "reference", length = 100)
    private String reference;

    public enum TransferDirection {
        INBOUND, OUTBOUND
    }

    public enum TransferStatus {
        PENDING, PROCESSING, COMPLETED, FAILED
    }
}
