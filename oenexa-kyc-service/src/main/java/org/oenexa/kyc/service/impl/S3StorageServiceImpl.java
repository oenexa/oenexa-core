package org.oenexa.kyc.service.impl;

import org.oenexa.kyc.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Generates storage object locations for uploaded KYC verification documents.
 */
@Service
public class S3StorageServiceImpl implements StorageService {

    private static final String BASE_URL = "https://storage.oenexa.com/kyc/";
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "pdf");

    @Override
    public String uploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded document file must not be empty");
        }
        String extension = resolveSafeExtension(file.getOriginalFilename());
        return BASE_URL + UUID.randomUUID() + "." + extension;
    }

    private String resolveSafeExtension(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "jpg";
        }
        String candidate = originalFilename.substring(originalFilename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.contains(candidate) ? candidate : "jpg";
    }
}
