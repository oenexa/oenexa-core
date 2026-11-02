package org.oenexa.kyc.service.impl;

import org.oenexa.kyc.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
public class S3StorageServiceImpl implements StorageService {

    @Override
    public String uploadFile(MultipartFile file) {
        String fileName = UUID.randomUUID().toString() + ".jpg";
        return "https://storage.oenexa.com/kyc/" + fileName;
    }
}
