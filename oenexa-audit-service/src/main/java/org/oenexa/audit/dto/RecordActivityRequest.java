package org.oenexa.audit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordActivityRequest {

    private String correlationId;

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotBlank(message = "Activity type cannot be blank")
    private String activityType;

    private String ipAddress;
    private String userAgent;
    private String metadata;
    private String status;
}
