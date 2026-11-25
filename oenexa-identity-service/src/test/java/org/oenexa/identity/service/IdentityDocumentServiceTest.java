package org.oenexa.identity.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.DocumentUploadDtoRequest;
import org.oenexa.identity.dto.DocumentVerificationDtoRequest;
import org.oenexa.identity.dto.IdentityDocumentDto;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeIdentityDocumentRepository;
import org.oenexa.identity.repository.fake.InMemoryIdentityVerificationRepos.FakeIdentityEventPublisher;
import org.oenexa.identity.service.impl.IdentityDocumentServiceImpl;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityDocumentServiceTest {

    private FakeIdentityDocumentRepository docRepo;
    private FakeIdentityEventPublisher eventPublisher;
    private IdentityDocumentService docService;

    @BeforeEach
    void setUp() {
        docRepo = new FakeIdentityDocumentRepository();
        eventPublisher = new FakeIdentityEventPublisher();
        docService = new IdentityDocumentServiceImpl(docRepo, eventPublisher);
    }

    @Test
    @DisplayName("Given valid document with unexpired date, When uploadDocument is called, Then status is VERIFIED and OCR extracted")
    void testUploadDocument_Verified() {
        DocumentUploadDtoRequest request = new DocumentUploadDtoRequest(
                "ID-100", "cust-doc-1", IdentityType.PASSPORT, "DOC-123456", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(8), "s3://vault/doc.enc", null
        );

        IdentityDocumentDto dto = docService.uploadDocument(request);

        assertThat(dto.documentId()).startsWith("DOC-");
        assertThat(dto.documentStatus()).isEqualTo("VERIFIED");
        assertThat(dto.checksumValid()).isTrue();
        assertThat(dto.forgeryDetected()).isFalse();
        assertThat(dto.mrzData()).contains("DOC-123456");

        List<IdentityDocumentDto> list = docService.getDocumentsByCustomer("cust-doc-1");
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given expired document or invalid MRZ, When uploadDocument is called, Then status is REJECTED")
    void testUploadDocument_ExpiredOrInvalid() {
        // Expired
        DocumentUploadDtoRequest expiredReq = new DocumentUploadDtoRequest(
                "ID-101", "cust-doc-2", IdentityType.PASSPORT, "DOC-EXPIRED", "USA",
                LocalDate.now().minusYears(10), LocalDate.now().minusDays(1), null, null
        );
        IdentityDocumentDto expiredDto = docService.uploadDocument(expiredReq);
        assertThat(expiredDto.documentStatus()).isEqualTo("REJECTED");

        // Invalid MRZ
        DocumentUploadDtoRequest invalidMrzReq = new DocumentUploadDtoRequest(
                "ID-102", "cust-doc-3", IdentityType.PASSPORT, "DOC-BADMRZ", "USA",
                null, LocalDate.now().plusYears(5), null, "INVALID_CORRUPT_MRZ"
        );
        IdentityDocumentDto invalidMrzDto = docService.uploadDocument(invalidMrzReq);
        assertThat(invalidMrzDto.documentStatus()).isEqualTo("REJECTED");
        assertThat(invalidMrzDto.checksumValid()).isFalse();
    }

    @Test
    @DisplayName("Given duplicate document number uploaded by different customer, When uploadDocument is called, Then forgery detected and REJECTED")
    void testUploadDocument_DuplicateForgery() {
        // First customer uploads valid doc
        DocumentUploadDtoRequest firstReq = new DocumentUploadDtoRequest(
                "ID-201", "cust-legit", IdentityType.PASSPORT, "SHARED-PASSPORT-99", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(5), null, null
        );
        docService.uploadDocument(firstReq);

        // Second customer uploads same doc number
        DocumentUploadDtoRequest secondReq = new DocumentUploadDtoRequest(
                "ID-202", "cust-fraud", IdentityType.PASSPORT, "SHARED-PASSPORT-99", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(5), null, null
        );
        IdentityDocumentDto fraudDto = docService.uploadDocument(secondReq);

        assertThat(fraudDto.forgeryDetected()).isTrue();
        assertThat(fraudDto.documentStatus()).isEqualTo("REJECTED");
    }

    @Test
    @DisplayName("Given same customer uploading same document number again, When uploadDocument is called, Then forgery is false")
    void testUploadDocument_SameCustomerDuplicate() {
        DocumentUploadDtoRequest req = new DocumentUploadDtoRequest(
                "ID-SAME", "cust-same-doc", IdentityType.PASSPORT, "DOC-SAME-99", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(5), null, null
        );
        docService.uploadDocument(req);

        IdentityDocumentDto secondDto = docService.uploadDocument(req);
        assertThat(secondDto.forgeryDetected()).isFalse();
        assertThat(secondDto.documentStatus()).isEqualTo("VERIFIED");
    }

    @Test
    @DisplayName("Given existing document, When verifyDocument is called with valid and invalid MRZ, Then status is updated")
    void testVerifyDocument() {
        DocumentUploadDtoRequest uploadReq = new DocumentUploadDtoRequest(
                "ID-301", "cust-verify", IdentityType.PASSPORT, "DOC-TO-VERIFY", "USA",
                LocalDate.now().minusYears(1), LocalDate.now().plusYears(5), null, null
        );
        IdentityDocumentDto uploaded = docService.uploadDocument(uploadReq);

        // Re-verify with valid MRZ
        DocumentVerificationDtoRequest verifyReq1 = new DocumentVerificationDtoRequest(
                uploaded.documentId(), "P<USA<<DOC-TO-VERIFY<20300101<7", "DOC-TO-VERIFY", "2030-01-01", "USA"
        );
        IdentityDocumentDto verified = docService.verifyDocument(verifyReq1);
        assertThat(verified.documentStatus()).isEqualTo("VERIFIED");

        // Re-verify with corrupt MRZ
        DocumentVerificationDtoRequest verifyReq2 = new DocumentVerificationDtoRequest(
                uploaded.documentId(), "CORRUPT", "DOC-TO-VERIFY", "2030-01-01", "USA"
        );
        IdentityDocumentDto rejected = docService.verifyDocument(verifyReq2);
        assertThat(rejected.documentStatus()).isEqualTo("REJECTED");

        // Re-verify with null MRZ
        DocumentVerificationDtoRequest verifyReqNullMrz = new DocumentVerificationDtoRequest(
                uploaded.documentId(), null, "DOC-TO-VERIFY", "2030-01-01", "USA"
        );
        IdentityDocumentDto verifiedNullMrz = docService.verifyDocument(verifyReqNullMrz);
        assertThat(verifiedNullMrz.documentStatus()).isEqualTo("REJECTED");

        // Expired document with valid MRZ
        DocumentUploadDtoRequest expReq = new DocumentUploadDtoRequest(
                "ID-EXP", "cust-exp", IdentityType.PASSPORT, "DOC-EXP", "USA",
                null, LocalDate.now().minusDays(5), null, "P<USA<<DOC-EXP<20200101<7"
        );
        IdentityDocumentDto expDoc = docService.uploadDocument(expReq);
        DocumentVerificationDtoRequest verifyExpired = new DocumentVerificationDtoRequest(
                expDoc.documentId(), "P<USA<<DOC-EXP<20200101<7", "DOC-EXP", "2020-01-01", "USA"
        );
        IdentityDocumentDto expVerified = docService.verifyDocument(verifyExpired);
        assertThat(expVerified.documentStatus()).isEqualTo("REJECTED");

        // Short MRZ
        DocumentUploadDtoRequest shortMrzReq = new DocumentUploadDtoRequest(
                "ID-SHORT", "cust-short", IdentityType.PASSPORT, "DOC-S", "USA",
                null, LocalDate.now().plusYears(1), null, "SHORT"
        );
        IdentityDocumentDto shortDoc = docService.uploadDocument(shortMrzReq);
        assertThat(shortDoc.documentStatus()).isEqualTo("REJECTED");

        // Null dates
        docRepo.autoSetDates = false;
        DocumentUploadDtoRequest nullDateReq = new DocumentUploadDtoRequest(
                "ID-NODATE", "cust-nodate", IdentityType.PASSPORT, "DOC-NODATE", "USA",
                null, LocalDate.now().plusYears(1), null, null
        );
        IdentityDocumentDto nullDateDoc = docService.uploadDocument(nullDateReq);
        assertThat(nullDateDoc.createdAt()).isNotNull();

        // Not found
        assertThatThrownBy(() -> docService.verifyDocument(new DocumentVerificationDtoRequest("NON_EXISTENT", null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
