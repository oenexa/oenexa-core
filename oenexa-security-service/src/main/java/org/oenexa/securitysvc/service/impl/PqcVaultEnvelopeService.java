package org.oenexa.securitysvc.service.impl;

import org.oenexa.security.pqc.MlKem768EnvelopeCipher;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Post-Quantum KMS / Vault DEK Wrapping Service (Phase PQC-3).
 * Uses Java 25 native FIPS 203 ML-KEM-768 + AES-256-GCM envelope encryption
 * with versioned master KEK rotation so previously wrapped secrets remain decryptable.
 */
@Service
public class PqcVaultEnvelopeService {

    public record WrappedSecret(
            String keyVersionId,
            String algorithm,
            String encapsulationHex,
            String ivHex,
            String ciphertextHex,
            Instant wrappedAt
    ) {}

    private final Map<String, KeyPair> kemKeyVersions = new ConcurrentHashMap<>();
    private final AtomicReference<String> activeKeyVersionId = new AtomicReference<>();

    public PqcVaultEnvelopeService() {
        rotateMasterKemKeyPair();
    }

    public String rotateMasterKemKeyPair() {
        String versionId = "mlkem768_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        KeyPair kp = MlKem768EnvelopeCipher.generateKeyPair();
        kemKeyVersions.put(versionId, kp);
        activeKeyVersionId.set(versionId);
        return versionId;
    }

    public String getActiveKeyVersionId() {
        return activeKeyVersionId.get();
    }

    public int getKeyVersionCount() {
        return kemKeyVersions.size();
    }

    public WrappedSecret wrapSecret(String secretPlaintext, String contextAad) {
        if (secretPlaintext == null || secretPlaintext.isEmpty()) {
            throw new IllegalArgumentException("secretPlaintext must not be empty");
        }
        String keyId = activeKeyVersionId.get();
        KeyPair kp = kemKeyVersions.get(keyId);
        byte[] aadBytes = contextAad != null ? contextAad.getBytes(StandardCharsets.UTF_8) : null;
        SealedEnvelope env = MlKem768EnvelopeCipher.seal(
                kp.getPublic(),
                secretPlaintext.getBytes(StandardCharsets.UTF_8),
                aadBytes
        );
        return new WrappedSecret(
                keyId,
                env.algorithm(),
                env.encapsulationHex(),
                env.ivHex(),
                env.ciphertextHex(),
                Instant.now()
        );
    }

    public String unwrapSecret(WrappedSecret wrapped, String contextAad) {
        if (wrapped == null || wrapped.keyVersionId() == null) {
            throw new IllegalArgumentException("wrapped secret and keyVersionId are required");
        }
        KeyPair kp = kemKeyVersions.get(wrapped.keyVersionId());
        if (kp == null) {
            throw new IllegalArgumentException("Unknown ML-KEM-768 master key version: " + wrapped.keyVersionId());
        }
        SealedEnvelope env = new SealedEnvelope(
                wrapped.algorithm(),
                wrapped.encapsulationHex(),
                wrapped.ivHex(),
                wrapped.ciphertextHex()
        );
        byte[] aadBytes = contextAad != null ? contextAad.getBytes(StandardCharsets.UTF_8) : null;
        byte[] plaintext = MlKem768EnvelopeCipher.open(kp.getPrivate(), env, aadBytes);
        return new String(plaintext, StandardCharsets.UTF_8);
    }
}
