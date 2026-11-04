package org.oenexa.identity.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.identity.dto.DocumentUploadDtoRequest;
import org.oenexa.identity.dto.DocumentVerificationDtoRequest;
import org.oenexa.identity.dto.IdentityDocumentDto;
import org.oenexa.identity.service.IdentityDocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/documents")
@RequiredArgsConstructor
public class DocumentController {

    private final IdentityDocumentService documentService;

    @PostMapping
    public ResponseEntity<ApiResponse<IdentityDocumentDto>> uploadDocument(@Valid @RequestBody DocumentUploadDtoRequest request) {
        IdentityDocumentDto dto = documentService.uploadDocument(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Document uploaded and OCR processed successfully", dto));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<IdentityDocumentDto>> verifyDocument(@Valid @RequestBody DocumentVerificationDtoRequest request) {
        IdentityDocumentDto dto = documentService.verifyDocument(request);
        return ResponseEntity.ok(ApiResponse.success("Document verification completed", dto));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<IdentityDocumentDto>>> getDocumentsByCustomer(@PathVariable("customerId") String customerId) {
        List<IdentityDocumentDto> list = documentService.getDocumentsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer documents retrieved", list));
    }
}
