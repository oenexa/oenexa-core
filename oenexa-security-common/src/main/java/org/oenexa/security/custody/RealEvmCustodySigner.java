package org.oenexa.security.custody;

import org.oenexa.security.custody.Bip32HdKeyEngine.ExtendedPrivateKey;
import org.oenexa.security.custody.Secp256k1Curve.EcdsaSignature;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

/**
 * Phase CUSTODY-3: Real Spendable EVM Address Derivation (EIP-55) and EIP-1559 Raw Transaction Signer.
 *
 * <p>Produces real, spendable Ethereum/EVM addresses from BIP-32/44 secp256k1 private keys and
 * RLP-encoded EIP-1559 type-2 raw transactions ready for live Sepolia / Mainnet JSON-RPC broadcast.</p>
 */
public final class RealEvmCustodySigner {

    private static final HexFormat HEX = HexFormat.of();

    public record Eip1559TxRequest(
            long chainId,
            long nonce,
            BigInteger maxPriorityFeePerGasWei,
            BigInteger maxFeePerGasWei,
            long gasLimit,
            String toAddress,
            BigInteger valueWei,
            byte[] data
    ) {}

    public record SignedEvmTx(
            String fromAddress,
            String txHash,
            String signedRawTxHex
    ) {}

    private RealEvmCustodySigner() {
    }

    /**
     * Derives the real EIP-55 checksummed EVM address from a 32-byte secp256k1 private key.
     */
    public static String deriveEvmAddress(byte[] privateKey32) {
        if (privateKey32 == null || privateKey32.length != 32) {
            throw new IllegalArgumentException("privateKey32 must be 32 bytes");
        }
        byte[] pub64 = Secp256k1Curve.uncompressedPublicKey64(new BigInteger(1, privateKey32));
        byte[] hash = Keccak256.digest(pub64);
        String lowerHex = HEX.formatHex(Arrays.copyOfRange(hash, 12, 32));
        return toEip55ChecksumAddress(lowerHex);
    }

    public static String deriveEvmAddress(ExtendedPrivateKey key) {
        byte[] priv = key.privateKeyCopy();
        try {
            return deriveEvmAddress(priv);
        } finally {
            Arrays.fill(priv, (byte) 0);
        }
    }

    public static String toEip55ChecksumAddress(String addressHexNoPrefix) {
        String lower = addressHexNoPrefix.toLowerCase();
        String hashHex = Keccak256.digestHex(lower.getBytes(StandardCharsets.US_ASCII));
        StringBuilder sb = new StringBuilder(42);
        sb.append("0x");
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c >= 'a' && c <= 'f' && Character.digit(hashHex.charAt(i), 16) >= 8) {
                sb.append(Character.toUpperCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Signs an EIP-1559 (type 0x02) Ethereum/EVM transaction using RFC 6979 secp256k1 ECDSA
     * and returns the 0x02-prefixed RLP raw transaction hex ready for {@code eth_sendRawTransaction}.
     */
    public static SignedEvmTx signEip1559Transaction(byte[] privateKey32, Eip1559TxRequest req) {
        if (req == null || req.toAddress() == null || !req.toAddress().matches("^0x[0-9a-fA-F]{40}$")) {
            throw new IllegalArgumentException("Valid 0x-prefixed 20-byte EVM toAddress is required");
        }
        String from = deriveEvmAddress(privateKey32);
        byte[] toBytes = HEX.parseHex(req.toAddress().substring(2));
        byte[] dataBytes = req.data() != null ? req.data() : new byte[0];

        byte[] unsignedList = rlpEncodeList(List.of(
                rlpEncodeBigInt(BigInteger.valueOf(req.chainId())),
                rlpEncodeBigInt(BigInteger.valueOf(req.nonce())),
                rlpEncodeBigInt(req.maxPriorityFeePerGasWei()),
                rlpEncodeBigInt(req.maxFeePerGasWei()),
                rlpEncodeBigInt(BigInteger.valueOf(req.gasLimit())),
                rlpEncodeBytes(toBytes),
                rlpEncodeBigInt(req.valueWei()),
                rlpEncodeBytes(dataBytes),
                rlpEncodeList(List.of()) // empty accessList
        ));

        byte[] signingPayload = prependType2(unsignedList);
        byte[] sigHash = Keccak256.digest(signingPayload);
        EcdsaSignature sig = Secp256k1Curve.signDeterministic(privateKey32, sigHash);

        byte[] signedList = rlpEncodeList(List.of(
                rlpEncodeBigInt(BigInteger.valueOf(req.chainId())),
                rlpEncodeBigInt(BigInteger.valueOf(req.nonce())),
                rlpEncodeBigInt(req.maxPriorityFeePerGasWei()),
                rlpEncodeBigInt(req.maxFeePerGasWei()),
                rlpEncodeBigInt(BigInteger.valueOf(req.gasLimit())),
                rlpEncodeBytes(toBytes),
                rlpEncodeBigInt(req.valueWei()),
                rlpEncodeBytes(dataBytes),
                rlpEncodeList(List.of()),
                rlpEncodeBigInt(BigInteger.valueOf(sig.yParity())),
                rlpEncodeBigInt(sig.r()),
                rlpEncodeBigInt(sig.s())
        ));

        byte[] rawTx = prependType2(signedList);
        String txHash = "0x" + Keccak256.digestHex(rawTx);
        return new SignedEvmTx(from, txHash, "0x" + HEX.formatHex(rawTx));
    }

    private static byte[] prependType2(byte[] rlpPayload) {
        byte[] out = new byte[1 + rlpPayload.length];
        out[0] = 0x02;
        System.arraycopy(rlpPayload, 0, out, 1, rlpPayload.length);
        return out;
    }

    static byte[] rlpEncodeBigInt(BigInteger value) {
        if (value == null || value.signum() == 0) {
            return rlpEncodeBytes(new byte[0]);
        }
        byte[] raw = value.toByteArray();
        if (raw.length > 1 && raw[0] == 0x00) {
            raw = Arrays.copyOfRange(raw, 1, raw.length);
        }
        return rlpEncodeBytes(raw);
    }

    static byte[] rlpEncodeBytes(byte[] bytes) {
        if (bytes.length == 1 && (bytes[0] & 0xFF) < 0x80) {
            return bytes;
        }
        return wrapWithLengthPrefix(bytes, 0x80);
    }

    static byte[] rlpEncodeList(List<byte[]> encodedItems) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        for (byte[] item : encodedItems) {
            baos.writeBytes(item);
        }
        return wrapWithLengthPrefix(baos.toByteArray(), 0xC0);
    }

    private static byte[] wrapWithLengthPrefix(byte[] payload, int baseOffset) {
        if (payload.length <= 55) {
            byte[] out = new byte[1 + payload.length];
            out[0] = (byte) (baseOffset + payload.length);
            System.arraycopy(payload, 0, out, 1, payload.length);
            return out;
        }
        byte[] lenBytes = toMinimalBigEndian(payload.length);
        byte[] out = new byte[1 + lenBytes.length + payload.length];
        out[0] = (byte) (baseOffset + 55 + lenBytes.length);
        System.arraycopy(lenBytes, 0, out, 1, lenBytes.length);
        System.arraycopy(payload, 0, out, 1 + lenBytes.length, payload.length);
        return out;
    }

    private static byte[] toMinimalBigEndian(int len) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        for (int shift = 24; shift >= 0; shift -= 8) {
            int b = (len >>> shift) & 0xFF;
            if (b != 0 || baos.size() > 0) {
                baos.write(b);
            }
        }
        return baos.toByteArray();
    }
}
