package org.oenexa.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterMonitoredAddressRequest {
    @NotNull(message = "userId is required")
    private Long userId;

    private Long walletId;

    @NotBlank(message = "blockchain is required")
    private String blockchain;

    @NotBlank(message = "currency is required")
    private String currency;

    @NotBlank(message = "address is required")
    private String address;

    private String memoTag;
}
