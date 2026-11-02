package org.oenexa.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="wallet_balances")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class WalletBalanceEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long walletId;
    
    @Builder.Default
    @Column(nullable = false, precision = 36, scale = 18)
    private BigDecimal available = BigDecimal.ZERO;
    
    @Builder.Default
    @Column(nullable = false, precision = 36, scale = 18)
    private BigDecimal locked = BigDecimal.ZERO;
    
    @Column(insertable = false, updatable = false)
    private BigDecimal total;
    
    private LocalDateTime lastUpdated;
    
    @Version
    private Long version;

    public BigDecimal getTotal() {
        if (total != null) {
            return total;
        }
        if (available != null && locked != null) {
            return available.add(locked);
        }
        if (available != null) {
            return available;
        }
        return BigDecimal.ZERO;
    }
}
