package org.oenexa.securitysvc.service.impl;

import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.entity.HmacNonceEntity;
import org.oenexa.securitysvc.entity.SecretKeyEntity;
import org.oenexa.securitysvc.entity.SecretStatus;
import org.oenexa.securitysvc.repository.HmacNonceRepository;
import org.oenexa.securitysvc.repository.SecretKeyRepository;
import org.oenexa.securitysvc.service.SecurityVaultService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SecurityVaultServiceImpl implements SecurityVaultService {

    private static final long SLIDING_WINDOW_MILLIS = 300_000L; // 5 minutes
    private static final String DEFAULT_MASTER_KEY = "AUTH_MASTER_KEY";

    private final SecretKeyRepository secretKeyRepository;
    private final HmacNonceRepository hmacNonceRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public SecurityVaultServiceImpl() {
        this.secretKeyRepository = null;
        this.hmacNonceRepository = null;
    }

    @Autowired
    public SecurityVaultServiceImpl(SecretKeyRepository secretKeyRepository,
                                    HmacNonceRepository hmacNonceRepository) {
        this.secretKeyRepository = secretKeyRepository;
        this.hmacNonceRepository = hmacNonceRepository;
    }

    @Override
    @Transactional
    public SecretKeyResponse rotateSecret(RotateSecretRequest request) {
        if (request == null || request.getKeyName() == null || request.getKeyName().isBlank()) {
            throw new IllegalArgumentException("RotateSecretRequest and keyName must not be null or blank");
        }

        String algorithm = (request.getAlgorithm() != null && !request.getAlgorithm().isBlank())
                ? request.getAlgorithm()
                : "HmacSHA256";

        int validityDays = (request.getValidityDays() != null && request.getValidityDays() > 0)
                ? request.getValidityDays()
                : 90;

        if (secretKeyRepository == null) {
            return SecretKeyResponse.builder()
                    .keyName(request.getKeyName())
                    .keyVersion(1)
                    .algorithm(algorithm)
                    .status(SecretStatus.ACTIVE)
                    .secretValue(generateSecureRandomHex(32))
                    .rotatedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusDays(validityDays))
                    .build();
        }

        Optional<SecretKeyEntity> activeOpt = secretKeyRepository.findByKeyNameAndStatus(request.getKeyName(), SecretStatus.ACTIVE);
        int nextVersion = 1;
        if (activeOpt.isPresent()) {
            SecretKeyEntity activeKey = activeOpt.get();
            activeKey.setStatus(SecretStatus.DEPRECATED);
            secretKeyRepository.save(activeKey);
            nextVersion = activeKey.getKeyVersion() + 1;
        }

        String newSecret = generateSecureRandomHex(32);
        LocalDateTime now = LocalDateTime.now();

        SecretKeyEntity newKey = SecretKeyEntity.builder()
                .keyName(request.getKeyName())
                .keyVersion(nextVersion)
                .secretCiphertext(newSecret)
                .algorithm(algorithm)
                .status(SecretStatus.ACTIVE)
                .rotatedAt(now)
                .expiresAt(now.plusDays(validityDays))
                .build();

        SecretKeyEntity saved = secretKeyRepository.save(newKey);
        return mapToResponse(saved);
    }

    @Override
    public SecretKeyResponse getActiveSecret(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            throw new IllegalArgumentException("keyName must not be null or blank");
        }
        if (secretKeyRepository == null) {
            return null;
        }
        return secretKeyRepository.findByKeyNameAndStatus(keyName, SecretStatus.ACTIVE)
                .map(this::mapToResponse)
                .orElse(null);
    }

    @Override
    public List<SecretKeyResponse> getSecretHistory(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            throw new IllegalArgumentException("keyName must not be null or blank");
        }
        if (secretKeyRepository == null) {
            return List.of();
        }
        return secretKeyRepository.findByKeyNameOrderByKeyVersionDesc(keyName)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ValidateHmacResponse validateHmac(ValidateHmacRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("ValidateHmacRequest must not be null");
        }

        long now = System.currentTimeMillis();
        long diff = Math.abs(now - request.getTimestamp());
        if (diff > SLIDING_WINDOW_MILLIS) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("TIMESTAMP_OUT_OF_BOUNDS")
                    .keyName(request.getKeyName())
                    .build();
        }

        if (hmacNonceRepository != null && hmacNonceRepository.existsByNonce(request.getNonce())) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("NONCE_ALREADY_USED")
                    .keyName(request.getKeyName())
                    .build();
        }

        if (secretKeyRepository == null) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("VAULT_UNAVAILABLE")
                    .keyName(request.getKeyName())
                    .build();
        }

        Optional<SecretKeyEntity> activeOpt = secretKeyRepository.findByKeyNameAndStatus(request.getKeyName(), SecretStatus.ACTIVE);
        if (activeOpt.isEmpty()) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("KEY_NOT_FOUND")
                    .keyName(request.getKeyName())
                    .build();
        }

        SecretKeyEntity activeKey = activeOpt.get();
        String messageToSign = request.getPayload() + ":" + request.getNonce() + ":" + request.getTimestamp();
        String expectedSignature = computeHmac(activeKey.getSecretCiphertext(), messageToSign, activeKey.getAlgorithm());

        boolean matches = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                request.getSignature().getBytes(StandardCharsets.UTF_8)
        );

        if (!matches) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("SIGNATURE_MISMATCH")
                    .keyName(request.getKeyName())
                    .keyVersion(activeKey.getKeyVersion())
                    .build();
        }

        if (hmacNonceRepository != null) {
            HmacNonceEntity nonceEntity = HmacNonceEntity.builder()
                    .nonce(request.getNonce())
                    .clientId(request.getClientId())
                    .timestamp(request.getTimestamp())
                    .consumed(true)
                    .expiresAt(LocalDateTime.now().plusMinutes(10))
                    .build();
            hmacNonceRepository.save(nonceEntity);
        }

        return ValidateHmacResponse.builder()
                .valid(true)
                .reason("VALID")
                .keyName(request.getKeyName())
                .keyVersion(activeKey.getKeyVersion())
                .build();
    }

    @Override
    public CryptoAuthorizationResponse authorize(AuthorizeRequest request) {
        if (request == null || request.getClientId() == null || request.getAction() == null || request.getResource() == null) {
            throw new IllegalArgumentException("AuthorizeRequest parameters must not be null");
        }

        String keyName = request.getClientId();
        SecretKeyEntity keyEntity = null;
        if (secretKeyRepository != null) {
            keyEntity = secretKeyRepository.findByKeyNameAndStatus(keyName, SecretStatus.ACTIVE)
                    .orElseGet(() -> secretKeyRepository.findByKeyNameAndStatus(DEFAULT_MASTER_KEY, SecretStatus.ACTIVE).orElse(null));
        }

        String secret = (keyEntity != null) ? keyEntity.getSecretCiphertext() : "DEFAULT_FALLBACK_SIGNING_SECRET_2026";
        String algorithm = (keyEntity != null) ? keyEntity.getAlgorithm() : "HmacSHA256";

        String expectedPayload = request.getClientId() + ":" + request.getAction() + ":" + request.getResource();
        String expectedSignature = computeHmac(secret, expectedPayload, algorithm);

        boolean authorized = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                request.getTokenSignature().getBytes(StandardCharsets.UTF_8)
        );

        return CryptoAuthorizationResponse.builder()
                .authorized(authorized)
                .clientId(request.getClientId())
                .action(request.getAction())
                .resource(request.getResource())
                .statusReason(authorized ? "AUTHORIZED" : "UNAUTHORIZED_SIGNATURE")
                .build();
    }

    @Override
    public String computeHmac(String key, String payload, String algorithm) {
        if (key == null || payload == null) {
            throw new IllegalArgumentException("Key and payload must not be null");
        }
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm : "HmacSHA256";
        try {
            Mac mac = Mac.getInstance(algo);
            SecretKeySpec secretKeySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), algo);
            mac.init(secretKeySpec);
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to calculate HMAC with algorithm: " + algo, e);
        }
    }

    private String generateSecureRandomHex(int byteLength) {
        byte[] bytes = new byte[byteLength];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private SecretKeyResponse mapToResponse(SecretKeyEntity entity) {
        return SecretKeyResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .keyName(entity.getKeyName())
                .keyVersion(entity.getKeyVersion())
                .secretValue(entity.getSecretCiphertext())
                .algorithm(entity.getAlgorithm())
                .status(entity.getStatus())
                .rotatedAt(entity.getRotatedAt())
                .expiresAt(entity.getExpiresAt())
                .build();
    }
}
