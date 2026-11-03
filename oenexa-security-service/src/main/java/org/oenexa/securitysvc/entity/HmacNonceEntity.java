package org.oenexa.securitysvc.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "hmac_nonces")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HmacNonceEntity extends AuditableEntity {

    @Column(name = "nonce", nullable = false, unique = true, length = 128)
    private String nonce;

    @Column(name = "client_id", nullable = false, length = 128)
    private String clientId;

    @Column(name = "timestamp", nullable = false)
    private Long timestamp;

    @Column(name = "consumed", nullable = false)
    private boolean consumed;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
