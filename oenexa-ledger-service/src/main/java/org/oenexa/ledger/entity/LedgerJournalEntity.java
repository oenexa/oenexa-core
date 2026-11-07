package org.oenexa.ledger.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ledger_journals")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerJournalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "journal_uuid", nullable = false, unique = true, length = 36)
    private String journalUuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 50)
    private JournalTransactionType transactionType;

    @Column(name = "reference_id", length = 255)
    private String referenceId;

    @Column(name = "reference_type", length = 50)
    private String referenceType;

    @Column(name = "currency", nullable = false, length = 20)
    private String currency;

    @Column(name = "total_debit", nullable = false, precision = 36, scale = 18)
    private BigDecimal totalDebit;

    @Column(name = "total_credit", nullable = false, precision = 36, scale = 18)
    private BigDecimal totalCredit;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private JournalStatus status;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "posted_at")
    private LocalDateTime postedAt;

    @Builder.Default
    @OneToMany(mappedBy = "journal", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<LedgerEntryEntity> entries = new ArrayList<>();

    public enum JournalTransactionType {
        DEPOSIT,
        WITHDRAWAL,
        TRADE_TRANSFER,
        BALANCE_LOCK,
        BALANCE_UNLOCK,
        FEE_COLLECTION,
        CUSTODY_SWEEP,
        ADJUSTMENT
    }

    public enum JournalStatus {
        POSTED,
        REVERSED
    }
}
