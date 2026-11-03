package org.oenexa.securitysvc.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizeRequest {

    @NotBlank(message = "clientId is required")
    private String clientId;

    @NotBlank(message = "action is required")
    private String action;

    @NotBlank(message = "resource is required")
    private String resource;

    @NotBlank(message = "tokenSignature is required")
    private String tokenSignature;
}
