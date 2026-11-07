package org.oenexa.ledger.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ledger_accounts")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerAccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_uuid", nullable = false, unique = true, length = 36)
    private String accountUuid;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 30)
    private AccountType accountType;

    @Column(name = "currency", nullable = false, length = 20)
    private String currency;

    @Builder.Default
    @Column(name = "balance", nullable = false, precision = 36, scale = 18)
    private BigDecimal balance = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private AccountStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public enum AccountType {
        USER_AVAILABLE,
        USER_LOCKED,
        USER_PENDING,
        USER_SETTLEMENT,
        SYSTEM_FEE,
        SYSTEM_RESERVE,
        VAULT_HOT,
        VAULT_COLD,
        EXCHANGE_CLEARING
    }

    public enum AccountStatus {
        ACTIVE,
        FROZEN,
        SUSPENDED
    }
}
