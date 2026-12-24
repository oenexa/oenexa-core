package org.oenexa.security.custody;

import org.oenexa.security.custody.Bip32HdKeyEngine.ExtendedPrivateKey;

import java.time.Instant;
import java.util.Arrays;
import java.util.function.Function;

/**
 * Phase CUSTODY-4: Production SPI for HSM / Cloud KMS / MPC-TSS master seed custody.
 * Ensures master seeds are encrypted at rest with post-quantum {@code ML-KEM-768 + AES-256-GCM}
 * envelopes and zeroized immediately after scoped derivation or signing operations.
 */
public interface CustodyKeyVaultSpi {

    record SealedSeedEnvelope(
            String keyId,
            int keyVersion,
            String provider,
            String algorithm,
            byte[] ciphertext,
            Instant sealedAt
    ) {
        public SealedSeedEnvelope {
            ciphertext = ciphertext == null ? null : Arrays.copyOf(ciphertext, ciphertext.length);
        }

        @Override
        public byte[] ciphertext() {
            return ciphertext == null ? null : Arrays.copyOf(ciphertext, ciphertext.length);
        }
    }

    /**
     * AutoCloseable wrapper that zeroizes the raw master seed bytes on close.
     */
    final class ZeroizableSeed implements AutoCloseable {
        private final byte[] seed;
        private boolean closed;

        public ZeroizableSeed(byte[] rawSeed) {
            if (rawSeed == null || rawSeed.length < 16 || rawSeed.length > 64) {
                throw new IllegalArgumentException("Master seed length must be between 16 and 64 bytes");
            }
            this.seed = Arrays.copyOf(rawSeed, rawSeed.length);
        }

        public byte[] seedView() {
            if (closed) {
                throw new IllegalStateException("ZeroizableSeed has already been zeroized");
            }
            return seed;
        }

        public boolean isClosed() {
            return closed;
        }

        @Override
        public void close() {
            Arrays.fill(seed, (byte) 0);
            closed = true;
        }
    }

    /**
     * Seals a raw BIP-32 master seed inside a post-quantum envelope bound to {@code keyId}.
     */
    SealedSeedEnvelope sealMasterSeed(String keyId, byte[] rawSeed);

    /**
     * Unseals a previously sealed master seed into a {@link ZeroizableSeed}.
     */
    ZeroizableSeed unsealMasterSeed(SealedSeedEnvelope envelope);

    /**
     * Unseals the master seed, derives the requested SLIP-0044 / BIP-44 hardened key, executes
     * {@code action}, and deterministically zeroizes both the master seed and derived child key.
     */
    default <T> T deriveAndExecute(
            SealedSeedEnvelope envelope,
            int coinType,
            int account,
            int addressIndex,
            Function<ExtendedPrivateKey, T> action
    ) {
        try (ZeroizableSeed seed = unsealMasterSeed(envelope);
             ExtendedPrivateKey childKey = Bip32HdKeyEngine.deriveBip44HardenedKey(
                     seed.seedView(), coinType, account, addressIndex)) {
            return action.apply(childKey);
        }
    }
}
