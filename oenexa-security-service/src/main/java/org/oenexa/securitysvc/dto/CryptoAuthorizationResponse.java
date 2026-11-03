package org.oenexa.securitysvc.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CryptoAuthorizationResponse {
    private boolean authorized;
    private String clientId;
    private String action;
    private String resource;
    private String statusReason;
}
