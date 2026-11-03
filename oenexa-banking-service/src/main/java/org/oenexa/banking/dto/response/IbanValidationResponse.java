package org.oenexa.banking.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IbanValidationResponse {

    private String iban;
    private boolean valid;
    private String countryCode;
    private String message;
}
