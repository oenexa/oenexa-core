package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "fee_schedules", indexes = {
    @Index(name = "idx_fee_asset_tier", columnList = "asset_id, tier")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeeScheduleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id", nullable = false)
    private Long assetId;

    @Column(name = "network_id")
    private Long networkId;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String tier = "STANDARD"; // STANDARD, VIP1, INSTITUTIONAL

    @Column(name = "maker_fee_percent", precision = 8, scale = 4, nullable = false)
    @Builder.Default
    private BigDecimal makerFeePercent = new BigDecimal("0.0000"); // 0.00% maker

    @Column(name = "taker_fee_percent", precision = 8, scale = 4, nullable = false)
    @Builder.Default
    private BigDecimal takerFeePercent = new BigDecimal("0.0500"); // 0.05% taker

    @Column(name = "fixed_withdrawal_fee", precision = 36, scale = 18, nullable = false)
    @Builder.Default
    private BigDecimal fixedWithdrawalFee = BigDecimal.ZERO;

    @Column(name = "percentage_withdrawal_fee", precision = 8, scale = 4, nullable = false)
    @Builder.Default
    private BigDecimal percentageWithdrawalFee = BigDecimal.ZERO;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
