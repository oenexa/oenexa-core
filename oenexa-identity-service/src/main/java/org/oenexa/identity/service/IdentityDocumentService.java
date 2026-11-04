package org.oenexa.identity.service;

import org.oenexa.identity.dto.DocumentUploadDtoRequest;
import org.oenexa.identity.dto.DocumentVerificationDtoRequest;
import org.oenexa.identity.dto.IdentityDocumentDto;

import java.util.List;

public interface IdentityDocumentService {
    IdentityDocumentDto uploadDocument(DocumentUploadDtoRequest request);
    IdentityDocumentDto verifyDocument(DocumentVerificationDtoRequest request);
    List<IdentityDocumentDto> getDocumentsByCustomer(String customerId);
}
