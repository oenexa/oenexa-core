package org.oenexa.securitysvc.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateHmacResponse {
    private boolean valid;
    private String reason;
    private String keyName;
    private Integer keyVersion;
}
