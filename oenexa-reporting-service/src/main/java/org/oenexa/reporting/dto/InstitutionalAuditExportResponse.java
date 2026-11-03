package org.oenexa.reporting.dto;

import lombok.*;
import org.oenexa.reporting.entity.ExportFormat;
import org.oenexa.reporting.entity.ReportStatus;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionalAuditExportResponse {
    private Long id;
    private String uuid;
    private String exportId;
    private String institutionName;
    private String requestedBy;
    private ExportFormat exportFormat;
    private String reportType;
    private LocalDate startDate;
    private LocalDate endDate;
    private String checksumSha256;
    private String downloadUrl;
    private Long recordCount;
    private ReportStatus status;
}
