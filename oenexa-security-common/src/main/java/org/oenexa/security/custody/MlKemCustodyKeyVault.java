package org.oenexa.security.custody;

import org.oenexa.security.pqc.MlKem768EnvelopeCipher;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    public static final String ALGORITHM = MlKem768EnvelopeCipher.ENVELOPE_ALGORITHM;
    private static final Logger log = LoggerFactory.getLogger(MlKemCustodyKeyVault.class);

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
        log.info("event=CUSTODY_KEY_REGISTERED version={}", updated.version());
        return updated.version();
    }

    @Override
    public SealedSeedEnvelope sealMasterSeed(String keyId, byte[] rawSeed) {
        ManagedKey managed = keyId == null ? null : keys.get(keyId);
        if (managed == null) {
            log.warn("event=CUSTODY_SEAL_REJECTED reason=unknown_key");
            throw new SecurityException("Unknown custody key");
        }
        if (rawSeed == null || rawSeed.length < 16 || rawSeed.length > 64) {
            throw new IllegalArgumentException("rawSeed must be between 16 and 64 bytes");
        }
        String provider = hsmHook.providerName();
        if (provider == null || provider.isBlank()) {
            throw wrappingUnavailable();
        }
        byte[] aad = buildAad(keyId, managed.version());
        SealedEnvelope pqcEnvelope = MlKem768EnvelopeCipher.seal(managed.mlKemKeyPair().getPublic(), rawSeed, aad);
        byte[] serialized = serializeEnvelope(pqcEnvelope);
        byte[] hsmWrapped = hsmHook.wrap(keyId, serialized);
        if (hsmWrapped == null || hsmWrapped.length == 0) {
            throw wrappingUnavailable();
        }
        log.info("event=CUSTODY_SEED_SEALED version={}", managed.version());
        return new SealedSeedEnvelope(
                keyId,
                managed.version(),
                provider,
                ALGORITHM,
                hsmWrapped,
                Instant.now()
        );
    }

    @Override
    public ZeroizableSeed unsealMasterSeed(SealedSeedEnvelope envelope) {
        if (envelope == null || envelope.keyId() == null || !ALGORITHM.equals(envelope.algorithm())
                || envelope.provider() == null || envelope.provider().isBlank()
                || !envelope.provider().equals(hsmHook.providerName())) {
            throw rejected("metadata");
        }
        byte[] ciphertext = envelope.ciphertext();
        if (ciphertext == null || ciphertext.length == 0) {
            throw rejected("missing_ciphertext");
        }
        ManagedKey managed = keys.get(envelope.keyId());
        if (managed == null || managed.version() != envelope.keyVersion()) {
            throw rejected("unknown_key_version");
        }
        byte[] aad = buildAad(envelope.keyId(), envelope.keyVersion());
        byte[] rawSeed = null;
        try {
            byte[] serialized = hsmHook.unwrap(envelope.keyId(), ciphertext);
            SealedEnvelope pqcEnvelope = deserializeEnvelope(serialized);
            rawSeed = MlKem768EnvelopeCipher.open(managed.mlKemKeyPair().getPrivate(), pqcEnvelope, aad);
            var seed = new ZeroizableSeed(rawSeed);
            log.info("event=CUSTODY_SEED_UNSEALED version={}", managed.version());
            return seed;
        } catch (RuntimeException ex) {
            throw rejected("unwrap_failed");
        } finally {
            if (rawSeed != null) {
                Arrays.fill(rawSeed, (byte) 0);
            }
        }
    }

    private static SecurityException wrappingUnavailable() {
        log.warn("event=CUSTODY_SEAL_REJECTED reason=invalid_provider_output");
        return new SecurityException("Custody wrapping unavailable");
    }

    private static SecurityException rejected(String reason) {
        log.warn("event=CUSTODY_UNSEAL_REJECTED reason={}", reason);
        return new SecurityException("Custody envelope rejected");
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
