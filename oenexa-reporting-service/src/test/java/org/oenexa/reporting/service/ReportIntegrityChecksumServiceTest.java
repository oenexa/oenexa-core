package org.oenexa.reporting.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.reporting.service.ReportIntegrityChecksumService.SignedReportManifest;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ReportIntegrityChecksumService SHA3-256 BDD Test Suite")
class ReportIntegrityChecksumServiceTest {

    @Test
    @DisplayName("Given exported regulatory report payload, When manifest generated and verified, Then succeeds for intact payload and rejects tampering")
    void givenReportPayload_whenManifestVerified_thenDetectsTampering() {
        // Given
        ReportIntegrityChecksumService service = new ReportIntegrityChecksumService();
        String csv = "user_id,asset,pnl_usd\n42,BTC,12500.00\n";

        // When
        SignedReportManifest manifest = service.createManifest("rep-2026-q4", "csv", csv);

        // Then
        assertEquals("CSV", manifest.format());
        assertEquals(64, manifest.sha3Checksum().length());
        assertTrue(service.verifyManifest(manifest, csv));
        assertFalse(service.verifyManifest(manifest, csv + "99,ETH,0.00\n"));
        assertFalse(service.verifyManifest(null, csv));
        assertFalse(service.verifyManifest(manifest, null));
        assertThrows(IllegalArgumentException.class, () -> service.createManifest("", "csv", csv));
    }
}
