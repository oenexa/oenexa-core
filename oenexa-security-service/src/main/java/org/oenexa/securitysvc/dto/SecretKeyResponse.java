package org.oenexa.securitysvc.dto;

import lombok.*;
import org.oenexa.securitysvc.entity.SecretStatus;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretKeyResponse {
    private Long id;
    private String uuid;
    private String keyName;
    private Integer keyVersion;
    private String secretValue;
    private String algorithm;
    private SecretStatus status;
    private LocalDateTime rotatedAt;
    private LocalDateTime expiresAt;
}
