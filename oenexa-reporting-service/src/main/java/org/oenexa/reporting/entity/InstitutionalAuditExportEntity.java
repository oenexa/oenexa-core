package org.oenexa.reporting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDate;

@Entity
@Table(name = "institutional_audit_exports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstitutionalAuditExportEntity extends AuditableEntity {

    @Column(name = "export_id", nullable = false, unique = true, length = 64)
    private String exportId;

    @Column(name = "institution_name", nullable = false, length = 128)
    private String institutionName;

    @Column(name = "requested_by", nullable = false, length = 128)
    private String requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "export_format", nullable = false, length = 32)
    private ExportFormat exportFormat;

    @Column(name = "report_type", nullable = false, length = 64)
    private String reportType;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    @Column(name = "download_url", nullable = false, length = 256)
    private String downloadUrl;

    @Column(name = "record_count")
    private Long recordCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReportStatus status;
}
