package org.oenexa.securitysvc.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "secret_keys")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretKeyEntity extends AuditableEntity {

    @Column(name = "key_name", nullable = false)
    private String keyName;

    @Column(name = "key_version", nullable = false)
    private Integer keyVersion;

    @Column(name = "secret_ciphertext", nullable = false, length = 1024)
    private String secretCiphertext;

    @Column(name = "algorithm", nullable = false, length = 64)
    private String algorithm;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private SecretStatus status;

    @Column(name = "rotated_at")
    private LocalDateTime rotatedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;
}
