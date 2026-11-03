package org.oenexa.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "payment_methods")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentMethodEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "method_type", nullable = false, length = 30)
    private MethodType methodType;

    @Column(name = "provider_token", nullable = false, length = 255)
    private String providerToken;

    @Column(name = "last_four", length = 4)
    private String lastFour;

    @Column(name = "brand", length = 50)
    private String brand;

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private MethodStatus status;

    public enum MethodType {
        CREDIT_CARD, DEBIT_CARD, BANK_ACCOUNT
    }

    public enum MethodStatus {
        ACTIVE, EXPIRED, DISABLED
    }
}
