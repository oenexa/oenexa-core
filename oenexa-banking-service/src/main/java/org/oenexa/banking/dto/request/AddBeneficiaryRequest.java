package org.oenexa.banking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddBeneficiaryRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotBlank(message = "Beneficiary legal name is required")
    private String name;

    @NotBlank(message = "Account number or IBAN is required")
    private String accountNumber;

    @NotBlank(message = "Bank name is required")
    private String bankName;

    private String swiftCode;
    private String routingNumber;
    private String currency;
    private String country;
}
