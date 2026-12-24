package org.oenexa.reporting.service;

import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Generates and verifies quantum-safe SHA3-256 integrity checksums for exported
 * regulatory, tax, and financial reports (CSV, JSON, PDF).
 */
@Service
public class ReportIntegrityChecksumService {

    public record SignedReportManifest(
            String reportId,
            String format,
            String sha3Checksum,
            int payloadLengthBytes,
            Instant generatedAt
    ) {}

    public SignedReportManifest createManifest(String reportId, String format, String reportPayload) {
        if (reportId == null || reportId.isBlank() || format == null || format.isBlank() || reportPayload == null) {
            throw new IllegalArgumentException("reportId, format, and reportPayload are required");
        }
        String normalizedId = reportId.trim();
        String normalizedFmt = format.trim().toUpperCase();
        String checksum = CryptoUtils.sha3_256(normalizedId + "|" + normalizedFmt + "|" + reportPayload);
        return new SignedReportManifest(
                normalizedId,
                normalizedFmt,
                checksum,
                reportPayload.length(),
                Instant.now()
        );
    }

    public boolean verifyManifest(SignedReportManifest manifest, String reportPayload) {
        if (manifest == null || reportPayload == null || manifest.sha3Checksum() == null) {
            return false;
        }
        String expected = CryptoUtils.sha3_256(
                manifest.reportId() + "|" + manifest.format() + "|" + reportPayload
        );
        return CryptoUtils.constantTimeEquals(expected, manifest.sha3Checksum());
    }
}
