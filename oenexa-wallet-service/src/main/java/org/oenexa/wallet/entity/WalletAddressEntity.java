package org.oenexa.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "wallet_addresses")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletAddressEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "currency", length = 20)
    private String currency;

    @Column(name = "blockchain", nullable = false, length = 50)
    private String blockchain;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Column(name = "address_tag", length = 100)
    private String addressTag;

    @Column(name = "is_internal")
    private Boolean isInternal;

    @Column(name = "label", length = 100)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20)
    private AddressStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public enum AddressStatus {
        ACTIVE,
        DISABLED
    }
}
