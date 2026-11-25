package org.oenexa.kyc.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.kyc.service.impl.S3StorageServiceImpl;
import org.oenexa.kyc.support.InMemoryMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("S3StorageServiceImpl Unit Test Suite")
class S3StorageServiceImplTest {

    private final S3StorageServiceImpl storageService = new S3StorageServiceImpl();

    @Test
    @DisplayName("Given valid allowed files, When uploadFile is called, Then preserve safe extension in returned URL")
    void testUploadFile_ValidFiles() {
        // Given
        InMemoryMultipartFile pdf = new InMemoryMultipartFile("file", "STATEMENT.PDF", "application/pdf", "pdf-bytes");
        InMemoryMultipartFile noExt = new InMemoryMultipartFile("file", "passport", "image/jpeg", "img-bytes");
        InMemoryMultipartFile unsafeExt = new InMemoryMultipartFile("file", "script.exe", "application/octet-stream", "bin");
        InMemoryMultipartFile nullName = new InMemoryMultipartFile("file", null, "image/png", "img");

        // When & Then
        assertThat(storageService.uploadFile(pdf)).startsWith("https://storage.oenexa.com/kyc/").endsWith(".pdf");
        assertThat(storageService.uploadFile(noExt)).startsWith("https://storage.oenexa.com/kyc/").endsWith(".jpg");
        assertThat(storageService.uploadFile(unsafeExt)).startsWith("https://storage.oenexa.com/kyc/").endsWith(".jpg");
        assertThat(storageService.uploadFile(nullName)).startsWith("https://storage.oenexa.com/kyc/").endsWith(".jpg");
    }

    @Test
    @DisplayName("Given null or empty file, When uploadFile is called, Then reject with IllegalArgumentException")
    void testUploadFile_EmptyOrNull_Throws() {
        // Given
        InMemoryMultipartFile empty = new InMemoryMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);

        // When & Then
        assertThatThrownBy(() -> storageService.uploadFile(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storageService.uploadFile(empty))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
