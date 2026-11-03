package org.oenexa.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.oenexa.reporting.entity.ExportFormat;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequestAuditExportRequest {

    @NotBlank(message = "institutionName is required")
    private String institutionName;

    @NotBlank(message = "requestedBy is required")
    private String requestedBy;

    @NotNull(message = "exportFormat is required")
    private ExportFormat exportFormat;

    @NotBlank(message = "reportType is required")
    private String reportType;

    @NotNull(message = "startDate is required")
    private LocalDate startDate;

    @NotNull(message = "endDate is required")
    private LocalDate endDate;

    private Long recordCount;
}
