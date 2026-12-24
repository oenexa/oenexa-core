package org.oenexa.security.custody;

import org.oenexa.security.pqc.MlKem768EnvelopeCipher;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Concrete JDK 25 {@code ML-KEM-768 + AES-256-GCM} implementation of {@link CustodyKeyVaultSpi}
 * with an optional external HSM/KMS wrapping hook for production PKCS#11 / Cloud KMS integration.
 */
public final class MlKemCustodyKeyVault implements CustodyKeyVaultSpi {

    public static final String ALGORITHM = "ML-KEM-768+AES-256-GCM";

    /**
     * Extension hook allowing PKCS#11 HSM, AWS KMS, GCP Cloud KMS, or HashiCorp Vault Transit
     * to apply an additional hardware-backed wrap/unwrap layer around the ML-KEM-768 envelope.
     */
    public interface HsmKeyWrappingHook {
        String providerName();
        byte[] wrap(String keyId, byte[] payload);
        byte[] unwrap(String keyId, byte[] wrappedPayload);

        static HsmKeyWrappingHook localMlKemOnly() {
            return new HsmKeyWrappingHook() {
                @Override
                public String providerName() {
                    return "JDK25-ML-KEM-768-LOCAL";
                }

                @Override
                public byte[] wrap(String keyId, byte[] payload) {
                    return payload;
                }

                @Override
                public byte[] unwrap(String keyId, byte[] wrappedPayload) {
                    return wrappedPayload;
                }
            };
        }
    }

    private record ManagedKey(int version, KeyPair mlKemKeyPair) {}

    private final Map<String, ManagedKey> keys = new ConcurrentHashMap<>();
    private final HsmKeyWrappingHook hsmHook;

    public MlKemCustodyKeyVault() {
        this(HsmKeyWrappingHook.localMlKemOnly());
    }

    public MlKemCustodyKeyVault(HsmKeyWrappingHook hsmHook) {
        this.hsmHook = Objects.requireNonNull(hsmHook, "hsmHook must not be null");
    }

    /**
     * Provisions or rotates a key-encapsulation keypair for {@code keyId}.
     */
    public int registerKey(String keyId) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be blank");
        }
        ManagedKey updated = keys.compute(keyId, (id, existing) -> {
            int nextVersion = existing == null ? 1 : existing.version() + 1;
            return new ManagedKey(nextVersion, MlKem768EnvelopeCipher.generateKeyPair());
        });
        return updated.version();
    }

    @Override
    public SealedSeedEnvelope sealMasterSeed(String keyId, byte[] rawSeed) {
        ManagedKey managed = keys.get(keyId);
        if (managed == null) {
            throw new SecurityException("Unknown custody keyId: " + keyId);
        }
        if (rawSeed == null || rawSeed.length < 16 || rawSeed.length > 64) {
            throw new IllegalArgumentException("rawSeed must be between 16 and 64 bytes");
        }
        byte[] aad = buildAad(keyId, managed.version());
        SealedEnvelope pqcEnvelope = MlKem768EnvelopeCipher.seal(managed.mlKemKeyPair().getPublic(), rawSeed, aad);
        byte[] serialized = serializeEnvelope(pqcEnvelope);
        byte[] hsmWrapped = hsmHook.wrap(keyId, serialized);
        return new SealedSeedEnvelope(
                keyId,
                managed.version(),
                hsmHook.providerName(),
                ALGORITHM,
                hsmWrapped,
                Instant.now()
        );
    }

    @Override
    public ZeroizableSeed unsealMasterSeed(SealedSeedEnvelope envelope) {
        if (envelope == null || envelope.ciphertext() == null) {
            throw new SecurityException("SealedSeedEnvelope must not be null");
        }
        ManagedKey managed = keys.get(envelope.keyId());
        if (managed == null || managed.version() != envelope.keyVersion()) {
            throw new SecurityException("Custody keyId/version mismatch for keyId=" + envelope.keyId());
        }
        byte[] aad = buildAad(envelope.keyId(), envelope.keyVersion());
        byte[] serialized = hsmHook.unwrap(envelope.keyId(), envelope.ciphertext());
        byte[] rawSeed = null;
        try {
            SealedEnvelope pqcEnvelope = deserializeEnvelope(serialized);
            rawSeed = MlKem768EnvelopeCipher.open(managed.mlKemKeyPair().getPrivate(), pqcEnvelope, aad);
            return new ZeroizableSeed(rawSeed);
        } catch (RuntimeException ex) {
            throw new SecurityException("Failed to unseal custody master seed for keyId=" + envelope.keyId(), ex);
        } finally {
            if (rawSeed != null) {
                Arrays.fill(rawSeed, (byte) 0);
            }
        }
    }

    private static byte[] serializeEnvelope(SealedEnvelope env) {
        return (env.algorithm() + "|" + env.encapsulationHex() + "|" + env.ivHex() + "|" + env.ciphertextHex())
                .getBytes(StandardCharsets.UTF_8);
    }

    private static SealedEnvelope deserializeEnvelope(byte[] bytes) {
        String[] parts = new String(bytes, StandardCharsets.UTF_8).split("\\|", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Malformed serialized ML-KEM-768 envelope");
        }
        return new SealedEnvelope(parts[0], parts[1], parts[2], parts[3]);
    }

    private static byte[] buildAad(String keyId, int version) {
        return ("oenexa:custody:seed:" + keyId + ":v" + version).getBytes(StandardCharsets.UTF_8);
    }
}
