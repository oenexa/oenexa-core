package org.oenexa.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "custody_sweeps")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustodySweepEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sweep_uuid", nullable = false, unique = true, length = 36)
    private String sweepUuid;

    @Column(name = "source_address", nullable = false, length = 255)
    private String sourceAddress;

    @Column(name = "source_type", nullable = false, length = 50)
    private String sourceType;

    @Column(name = "destination_address", nullable = false, length = 255)
    private String destinationAddress;

    @Column(name = "destination_type", nullable = false, length = 50)
    private String destinationType;

    @Column(name = "currency", nullable = false, length = 20)
    private String currency;

    @Column(name = "blockchain", nullable = false, length = 50)
    private String blockchain;

    @Column(name = "amount", nullable = false, precision = 36, scale = 18)
    private BigDecimal amount;

    @Builder.Default
    @Column(name = "network_fee", nullable = false, precision = 36, scale = 18)
    private BigDecimal networkFee = BigDecimal.ZERO;

    @Column(name = "tx_hash", length = 255)
    private String txHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SweepStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public enum SweepStatus {
        PENDING,
        IN_TRANSIT,
        CONFIRMED,
        FAILED
    }
}
