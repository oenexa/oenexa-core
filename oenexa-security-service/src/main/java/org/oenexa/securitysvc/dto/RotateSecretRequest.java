package org.oenexa.securitysvc.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RotateSecretRequest {

    @NotBlank(message = "keyName is required")
    private String keyName;

    @NotBlank(message = "algorithm is required")
    private String algorithm;

    @Min(value = 1, message = "validityDays must be positive")
    private Integer validityDays;
}
