package org.oenexa.securitysvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.util.AesEncryptionUtils;
import org.oenexa.common.util.CryptoUtils;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.entity.HmacNonceEntity;
import org.oenexa.securitysvc.entity.SecretKeyEntity;
import org.oenexa.securitysvc.entity.SecretStatus;
import org.oenexa.securitysvc.repository.HmacNonceRepository;
import org.oenexa.securitysvc.repository.SecretKeyRepository;
import org.oenexa.securitysvc.service.SecurityVaultService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Cryptographic Vault and HMAC Request Authentication service.
 * Encrypts secret material at rest using AES-256-GCM, enforces strict replay protection,
 * and fails closed whenever active signing keys are missing.
 */
@Slf4j
@Service
public class SecurityVaultServiceImpl implements SecurityVaultService {

    private static final String DEFAULT_MASTER_KEY = "AUTH_MASTER_KEY";
    private static final String MASKED_SECRET = "********";

    @Value("${oenexa.vault.max-timestamp-drift-ms:300000}")
    private long maxTimestampDriftMillis = 300_000L;

    private final SecretKeyRepository secretKeyRepository;
    private final HmacNonceRepository hmacNonceRepository;
    private final String vaultMasterKey;

    public SecurityVaultServiceImpl(
            SecretKeyRepository secretKeyRepository,
            HmacNonceRepository hmacNonceRepository
    ) {
        this(secretKeyRepository, hmacNonceRepository, "oenexa-test-ephemeral-vault-key-v1");
    }

    @Autowired
    public SecurityVaultServiceImpl(
            SecretKeyRepository secretKeyRepository,
            HmacNonceRepository hmacNonceRepository,
            @Value("${oenexa.vault.master-key:}") String vaultMasterKey
    ) {
        this.secretKeyRepository = Objects.requireNonNull(secretKeyRepository, "secretKeyRepository is required");
        this.hmacNonceRepository = Objects.requireNonNull(hmacNonceRepository, "hmacNonceRepository is required");
        this.vaultMasterKey = Objects.requireNonNull(vaultMasterKey, "vaultMasterKey must not be null");
    }

    @Override
    @Transactional
    public SecretKeyResponse rotateSecret(RotateSecretRequest request) {
        if (request == null || request.getKeyName() == null || request.getKeyName().isBlank()) {
            throw new IllegalArgumentException("Key name is required for rotation");
        }
        String keyName = request.getKeyName().trim();
        String algorithm = (request.getAlgorithm() == null || request.getAlgorithm().isBlank())
                ? "HmacSHA256" : request.getAlgorithm().trim();
        int validityDays = (request.getValidityDays() != null && request.getValidityDays() > 0)
                ? request.getValidityDays() : 90;

        List<SecretKeyEntity> existingKeys = secretKeyRepository.findByKeyNameOrderByKeyVersionDesc(keyName);
        int nextVersion = 1;
        for (SecretKeyEntity existing : existingKeys) {
            if (existing.getKeyVersion() != null && existing.getKeyVersion() >= nextVersion) {
                nextVersion = existing.getKeyVersion() + 1;
            }
            if (existing.getStatus() == SecretStatus.ACTIVE) {
                existing.setStatus(SecretStatus.DEPRECATED);
                secretKeyRepository.save(existing);
            }
        }

        String plaintextSecret = CryptoUtils.generateRandomToken(32);
        String encryptedSecret = encryptSecret(plaintextSecret);
        LocalDateTime now = LocalDateTime.now();

        SecretKeyEntity saved = secretKeyRepository.save(SecretKeyEntity.builder()
                .keyName(keyName)
                .keyVersion(nextVersion)
                .secretCiphertext(encryptedSecret)
                .algorithm(algorithm)
                .status(SecretStatus.ACTIVE)
                .rotatedAt(now)
                .expiresAt(now.plusDays(validityDays))
                .build());

        log.info("Rotated secret key={} to version={}", keyName, nextVersion);
        return toResponse(saved, plaintextSecret);
    }

    @Override
    public SecretKeyResponse getActiveSecret(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            throw new IllegalArgumentException("Key name is required");
        }
        return secretKeyRepository.findByKeyNameAndStatus(keyName.trim(), SecretStatus.ACTIVE)
                .map(entity -> toResponse(entity, MASKED_SECRET))
                .orElse(null);
    }

    @Override
    public List<SecretKeyResponse> getSecretHistory(String keyName) {
        if (keyName == null || keyName.isBlank()) {
            throw new IllegalArgumentException("Key name is required");
        }
        return secretKeyRepository.findByKeyNameOrderByKeyVersionDesc(keyName.trim()).stream()
                .map(entity -> toResponse(entity, MASKED_SECRET))
                .toList();
    }

    @Override
    @Transactional
    public ValidateHmacResponse validateHmac(ValidateHmacRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("ValidateHmacRequest must not be null");
        }
        long nowMillis = System.currentTimeMillis();
        long drift = Math.abs(nowMillis - request.getTimestamp());
        if (drift > maxTimestampDriftMillis) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("TIMESTAMP_OUT_OF_BOUNDS")
                    .keyName(request.getKeyName())
                    .build();
        }
        if (hmacNonceRepository.existsByNonce(request.getNonce())) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("NONCE_ALREADY_USED")
                    .keyName(request.getKeyName())
                    .build();
        }

        SecretKeyEntity activeKey = secretKeyRepository
                .findByKeyNameAndStatus(request.getKeyName(), SecretStatus.ACTIVE)
                .orElse(null);
        if (activeKey == null) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("KEY_NOT_FOUND")
                    .keyName(request.getKeyName())
                    .build();
        }

        String plaintextKey = decryptSecret(activeKey.getSecretCiphertext());
        String canonical = request.getPayload() + ":" + request.getNonce() + ":" + request.getTimestamp();
        String expectedSig = computeHmac(plaintextKey, canonical, activeKey.getAlgorithm());

        boolean valid = MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                request.getSignature().getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            return ValidateHmacResponse.builder()
                    .valid(false)
                    .reason("SIGNATURE_MISMATCH")
                    .keyName(request.getKeyName())
                    .keyVersion(activeKey.getKeyVersion())
                    .build();
        }

        hmacNonceRepository.save(HmacNonceEntity.builder()
                .nonce(request.getNonce())
                .clientId(request.getClientId())
                .timestamp(request.getTimestamp())
                .consumed(true)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build());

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
        SecretKeyEntity keyEntity = secretKeyRepository
                .findByKeyNameAndStatus(request.getClientId(), SecretStatus.ACTIVE)
                .orElseGet(() -> secretKeyRepository.findByKeyNameAndStatus(DEFAULT_MASTER_KEY, SecretStatus.ACTIVE)
                        .orElse(null));

        if (keyEntity == null || request.getTokenSignature() == null) {
            return CryptoAuthorizationResponse.builder()
                    .authorized(false)
                    .clientId(request.getClientId())
                    .action(request.getAction())
                    .resource(request.getResource())
                    .statusReason("KEY_NOT_FOUND")
                    .build();
        }

        String plaintextSecret = decryptSecret(keyEntity.getSecretCiphertext());
        String canonicalPayload = request.getClientId() + ":" + request.getAction() + ":" + request.getResource();
        String expectedSignature = computeHmac(plaintextSecret, canonicalPayload, "HmacSHA256");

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
        String algo = (algorithm == null || algorithm.isBlank()) ? "HmacSHA256" : algorithm;
        try {
            Mac mac = Mac.getInstance(algo);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), algo));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC computation failed for algorithm: " + algo, ex);
        }
    }

    private String encryptSecret(String plaintext) {
        if (vaultMasterKey.isBlank()) {
            throw new IllegalStateException("Vault master key (oenexa.vault.master-key) must be configured");
        }
        return AesEncryptionUtils.encrypt(plaintext, vaultMasterKey);
    }

    private String decryptSecret(String storedCiphertext) {
        if (vaultMasterKey.isBlank()) {
            throw new IllegalStateException("Vault master key (oenexa.vault.master-key) must be configured");
        }
        return AesEncryptionUtils.decrypt(storedCiphertext, vaultMasterKey);
    }

    private static SecretKeyResponse toResponse(SecretKeyEntity entity, String exposedValue) {
        return SecretKeyResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .keyName(entity.getKeyName())
                .keyVersion(entity.getKeyVersion())
                .secretValue(exposedValue)
                .algorithm(entity.getAlgorithm())
                .status(entity.getStatus())
                .rotatedAt(entity.getRotatedAt())
                .expiresAt(entity.getExpiresAt())
                .build();
    }
}
