package org.oenexa.securitysvc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateHmacRequest {

    @NotBlank(message = "clientId is required")
    private String clientId;

    @NotBlank(message = "keyName is required")
    private String keyName;

    @NotBlank(message = "payload is required")
    private String payload;

    @NotBlank(message = "signature is required")
    private String signature;

    @NotBlank(message = "nonce is required")
    private String nonce;

    @NotNull(message = "timestamp is required")
    private Long timestamp;
}
