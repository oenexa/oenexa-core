package org.oenexa.security.custody;

import java.util.HexFormat;

/**
 * Pure Ethereum Keccak-256 implementation (domain byte 0x01, pre-NIST padding).
 * Required for real EVM address derivation and EIP-1559 transaction hashing.
 */
public final class Keccak256 {

    private static final int RATE_BYTES = 136; // 1088 bits for Keccak-256
    private static final int OUTPUT_BYTES = 32;
    private static final HexFormat HEX = HexFormat.of();

    private static final long[] RC = {
            0x0000000000000001L, 0x0000000000008082L, 0x800000000000808AL, 0x8000000080008000L,
            0x000000000000808BL, 0x0000000080000001L, 0x8000000080008081L, 0x8000000000008009L,
            0x000000000000008AL, 0x0000000000000088L, 0x0000000080008009L, 0x000000008000000AL,
            0x000000008000808BL, 0x800000000000008BL, 0x8000000000008089L, 0x8000000000008003L,
            0x8000000000008002L, 0x8000000000000080L, 0x000000000000800AL, 0x800000008000000AL,
            0x8000000080008081L, 0x8000000000008080L, 0x0000000080000001L, 0x8000000080008008L
    };

    private static final int[] RHO_OFFSETS = {
            0, 1, 62, 28, 27, 36, 44, 6, 55, 20, 3, 10, 43,
            25, 39, 41, 45, 15, 21, 8, 18, 2, 61, 56, 14
    };

    private Keccak256() {
    }

    public static byte[] digest(byte[] input) {
        if (input == null) {
            throw new IllegalArgumentException("input must not be null");
        }
        long[] state = new long[25];
        int offset = 0;

        while (input.length - offset >= RATE_BYTES) {
            absorbBlock(state, input, offset);
            keccakF1600(state);
            offset += RATE_BYTES;
        }

        byte[] block = new byte[RATE_BYTES];
        int remaining = input.length - offset;
        System.arraycopy(input, offset, block, 0, remaining);
        block[remaining] ^= 0x01; // Original Keccak padding (Ethereum standard)
        block[RATE_BYTES - 1] ^= (byte) 0x80;
        absorbBlock(state, block, 0);
        keccakF1600(state);

        byte[] out = new byte[OUTPUT_BYTES];
        for (int i = 0; i < OUTPUT_BYTES / 8; i++) {
            long lane = state[i];
            for (int b = 0; b < 8; b++) {
                out[i * 8 + b] = (byte) (lane >>> (8 * b));
            }
        }
        return out;
    }

    public static String digestHex(byte[] input) {
        return HEX.formatHex(digest(input));
    }

    private static void absorbBlock(long[] state, byte[] data, int offset) {
        for (int i = 0; i < RATE_BYTES / 8; i++) {
            long lane = 0;
            for (int b = 0; b < 8; b++) {
                lane |= ((long) (data[offset + i * 8 + b] & 0xFF)) << (8 * b);
            }
            state[i] ^= lane;
        }
    }

    private static void keccakF1600(long[] a) {
        long[] c = new long[5];
        long[] d = new long[5];
        long[] b = new long[25];

        for (int round = 0; round < 24; round++) {
            // Theta
            for (int x = 0; x < 5; x++) {
                c[x] = a[x] ^ a[x + 5] ^ a[x + 10] ^ a[x + 15] ^ a[x + 20];
            }
            for (int x = 0; x < 5; x++) {
                d[x] = c[(x + 4) % 5] ^ Long.rotateLeft(c[(x + 1) % 5], 1);
            }
            for (int i = 0; i < 25; i++) {
                a[i] ^= d[i % 5];
            }

            // Rho and Pi
            for (int y = 0; y < 5; y++) {
                for (int x = 0; x < 5; x++) {
                    int idx = x + 5 * y;
                    int newX = y;
                    int newY = (2 * x + 3 * y) % 5;
                    b[newX + 5 * newY] = Long.rotateLeft(a[idx], RHO_OFFSETS[idx]);
                }
            }

            // Chi
            for (int y = 0; y < 5; y++) {
                int row = 5 * y;
                for (int x = 0; x < 5; x++) {
                    a[row + x] = b[row + x] ^ ((~b[row + ((x + 1) % 5)]) & b[row + ((x + 2) % 5)]);
                }
            }

            // Iota
            a[0] ^= RC[round];
        }
    }
}
