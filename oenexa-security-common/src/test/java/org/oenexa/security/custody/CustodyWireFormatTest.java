package org.oenexa.security.custody;

import org.bouncycastle.crypto.digests.KeccakDigest;
import org.bouncycastle.crypto.digests.RIPEMD160Digest;
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters;
import org.bouncycastle.crypto.ec.CustomNamedCurves;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.TxOutput;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.UtxoInput;
import org.oenexa.security.custody.RealEvmCustodySigner.Eip1559TxRequest;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustodyWireFormatTest {
    private static byte[] testScalar() {
        byte[] key = new byte[32];
        key[31] = 1;
        return key;
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 55, 56, 64, 135, 136, 137, 272})
    @DisplayName("Given messages at digest block boundaries, When hashing, Then Keccak and RIPEMD match Bouncy Castle")
    void checksDigestBoundaries(int length) {
        // Given
        byte[] data = new byte[length];
        for (int i = 0; i < length; i++) data[i] = (byte) i;
        var keccak = new KeccakDigest(256);
        var ripemd = new RIPEMD160Digest();
        byte[] expectedKeccak = new byte[keccak.getDigestSize()];
        byte[] expectedRipemd = new byte[ripemd.getDigestSize()];
        keccak.update(data, 0, length);
        ripemd.update(data, 0, length);
        keccak.doFinal(expectedKeccak, 0);
        ripemd.doFinal(expectedRipemd, 0);

        // When
        byte[] actualKeccak = Keccak256.digest(data);
        byte[] actualRipemd = Ripemd160.hash(data);

        // Then
        assertArrayEquals(expectedKeccak, actualKeccak);
        assertArrayEquals(expectedRipemd, actualRipemd);
    }

    @Test
    @DisplayName("Given no message, When hashing, Then missing input cannot become an empty digest")
    void rejectsMissingMessage() {
        // Given
        byte[] missing = null;
        // When
        var keccak = assertThrows(IllegalArgumentException.class, () -> Keccak256.digest(missing));
        var ripemd = assertThrows(IllegalArgumentException.class, () -> Ripemd160.hash(missing));
        // Then
        assertTrue(keccak.getMessage().contains("null"));
        assertTrue(ripemd.getMessage().contains("null"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    @DisplayName("Given an Ed25519 test vector, When deriving the public key, Then the complete encoded point matches Bouncy Castle")
    void checksEd25519Encoding(int fill) {
        // Given
        byte[] input = new byte[32];
        Arrays.fill(input, (byte) fill);
        var expected = new Ed25519PrivateKeyParameters(input, 0).generatePublicKey().getEncoded();
        // When
        var encoded = RealMultiChainAddressDeriver.deriveEd25519PublicKey(input);
        // Then
        assertArrayEquals(expected, encoded);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 6, 122, 153})
    @DisplayName("Given public point encoding vectors, When compressing, Then parity and leading zeros match Bouncy Castle")
    void checksKeyEncoding(int vector) {
        // Given
        var scalar = BigInteger.valueOf(vector);
        var expected = CustomNamedCurves.getByName("secp256k1").getG().multiply(scalar);
        // When
        var compressed = Secp256k1Curve.compressedPublicKey33(scalar);
        var uncompressed = Secp256k1Curve.uncompressedPublicKey64(scalar);
        // Then
        assertArrayEquals(expected.getEncoded(true), compressed);
        assertArrayEquals(Arrays.copyOfRange(expected.getEncoded(false), 1, 65), uncompressed);
    }

    @Test
    @DisplayName("Given a zero prefix, When encoding Base58, Then each leading zero byte produces one leading one")
    void preservesBase58Prefix() {
        // Given
        var data = new byte[]{0, 0, 1};
        // When
        String text = RealMultiChainAddressDeriver.encodeBase58(data);
        // Then
        assertEquals("112", text);
        assertEquals("11", RealMultiChainAddressDeriver.encodeBase58(new byte[2]));
    }

    @Test
    @DisplayName("Given a malformed key or digest, When signing or deriving addresses, Then every entry point rejects invalid sizes")
    void rejectsInvalidWidths() {
        // Given
        var key = testScalar();
        // When
        for (byte[] invalid : new byte[][]{null, new byte[31], new byte[33]}) {
            assertThrows(IllegalArgumentException.class, () -> RealEvmCustodySigner.deriveEvmAddress(invalid));
            assertThrows(IllegalArgumentException.class, () -> RealMultiChainAddressDeriver.deriveSolanaAddress(invalid));
            assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.signDeterministic(invalid, key));
            assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.signDeterministic(key, invalid));
            assertThrows(IllegalArgumentException.class, () ->
                    RealBitcoinSegWitSigner.signP2wpkhTransaction(invalid, List.of(), List.of(), 0));
        }
        // Then
        assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.scalarMultiplyG(null));
        assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.scalarMultiplyG(BigInteger.ZERO));
        assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.scalarMultiplyG(Secp256k1Curve.N));
        assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.signDeterministic(new byte[32], key));
        byte[] outOfRange = new byte[32];
        Arrays.fill(outOfRange, (byte) 0xff);
        assertThrows(IllegalArgumentException.class, () -> Secp256k1Curve.signDeterministic(outOfRange, key));
    }

    @Test
    @DisplayName("Given an incomplete Bitcoin transfer, When creating scripts or signing, Then invalid fields are refused")
    void rejectsInvalidBitcoinFields() {
        // Given
        var key = testScalar();
        var outputs = List.of(new TxOutput(1L, RealBitcoinSegWitSigner.p2wpkhScriptPubKey(new byte[20])));
        var inputs = List.of(new UtxoInput("ff", 0, 2L));
        // When
        for (byte[] invalid : new byte[][]{null, new byte[19], new byte[21]}) {
            assertThrows(IllegalArgumentException.class, () -> RealBitcoinSegWitSigner.p2wpkhScriptPubKey(invalid));
            assertThrows(IllegalArgumentException.class, () -> RealMultiChainAddressDeriver.encodeBech32SegWitV0("bc", invalid));
        }
        // Then
        assertThrows(IllegalArgumentException.class, () -> RealBitcoinSegWitSigner.signP2wpkhTransaction(key, null, outputs, 0));
        assertThrows(IllegalArgumentException.class, () -> RealBitcoinSegWitSigner.signP2wpkhTransaction(key, List.of(), outputs, 0));
        assertThrows(IllegalArgumentException.class, () -> RealBitcoinSegWitSigner.signP2wpkhTransaction(key, inputs, null, 0));
        assertThrows(IllegalArgumentException.class, () -> RealBitcoinSegWitSigner.signP2wpkhTransaction(key, inputs, List.of(), 0));
        var error = assertThrows(IllegalArgumentException.class, () ->
                RealBitcoinSegWitSigner.signP2wpkhTransaction(key, inputs, outputs, 0));
        assertTrue(error.getMessage().contains("txid"));
    }

    @ParameterizedTest
    @CsvSource({"252,fc", "253,fdfd00", "65535,fdffff", "65536,fe00000100"})
    @DisplayName("Given CompactSize boundaries, When serializing script bytes offline, Then the wire length is little endian")
    void checksCompactSize(int length, String prefix) {
        // Given a serialization fixture, never broadcast
        var inputs = List.of(new UtxoInput("aa".repeat(32), 0, 2L));
        var outputs = List.of(new TxOutput(1L, new byte[length]));
        // When
        var result = RealBitcoinSegWitSigner.signP2wpkhTransaction(testScalar(), inputs, outputs, 0);
        // Then skip version, witness flags, count, input, count and output value
        int offset = 4 + 2 + 1 + 41 + 1 + 8;
        assertTrue(result.rawHex().startsWith(prefix, offset * 2));
    }

    private static Eip1559TxRequest transfer(String destination, byte[] payload) {
        return new Eip1559TxRequest(11155111, 0, BigInteger.ONE, BigInteger.TWO, 21_000,
                destination, BigInteger.ONE, payload);
    }

    @Test
    @DisplayName("Given a valid EVM destination, When omitting call data, Then its signed transaction matches an empty payload")
    void distinguishesMissingAddressFromEmptyData() {
        // Given
        var key = testScalar();
        var address = "0x" + "1".repeat(40);
        // When
        var absent = RealEvmCustodySigner.signEip1559Transaction(key, transfer(address, null));
        var empty = RealEvmCustodySigner.signEip1559Transaction(key, transfer(address, new byte[0]));
        // Then
        assertEquals(empty, absent);
        assertEquals("0x" + Keccak256.digestHex(HexFormat.of().parseHex(absent.signedRawTxHex().substring(2))), absent.txHash());
        assertThrows(IllegalArgumentException.class, () -> RealEvmCustodySigner.signEip1559Transaction(key, null));
        assertThrows(IllegalArgumentException.class, () -> RealEvmCustodySigner.signEip1559Transaction(key, transfer(null, null)));
        assertThrows(IllegalArgumentException.class, () -> RealEvmCustodySigner.signEip1559Transaction(key, transfer("0x00", null)));
    }

    @Test
    @DisplayName("Given secp256k1 point edge cases and RFC 6979 retries, When executing group arithmetic and signing, Then identities and retry loop succeed")
    void verifiesSecp256k1GroupLawsAndRfc6979Retry() {
        // Given
        var g = Secp256k1Curve.scalarMultiplyG(BigInteger.ONE);
        var negG = new Secp256k1Curve.Point(g.x(), Secp256k1Curve.P.subtract(g.y()), false);
        var yZero = new Secp256k1Curve.Point(BigInteger.ONE, BigInteger.ZERO, false);

        // When / Then: elliptic curve group identities
        assertTrue(Secp256k1Curve.doublePoint(Secp256k1Curve.Point.INFINITY).infinity());
        assertTrue(Secp256k1Curve.doublePoint(yZero).infinity());
        assertEquals(g, Secp256k1Curve.add(g, Secp256k1Curve.Point.INFINITY));
        assertEquals(Secp256k1Curve.doublePoint(g), Secp256k1Curve.add(g, g));
        assertTrue(Secp256k1Curve.add(g, negG).infinity());

        // Short BigInteger left-padding into 32 bytes
        byte[] padded = new byte[32];
        Secp256k1Curve.copyUnsigned32(BigInteger.ONE, padded, 0);
        assertEquals(1, padded[31]);
        assertEquals(0, padded[0]);

        // RFC 6979 retry path: force first nonce candidate (call #5) to all-zeros so retry updates K and V
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var sig = Secp256k1Curve.signDeterministic(testScalar(), testScalar(), (k, d) -> {
            if (calls.incrementAndGet() == 5) {
                return new byte[32];
            }
            return Secp256k1Curve.hmac("HmacSHA256", k, d);
        });
        assertTrue(sig.r().signum() > 0 && sig.s().signum() > 0);
        assertTrue(sig.s().compareTo(Secp256k1Curve.HALF_N) <= 0);
        assertTrue(calls.get() > 5);

        // Unavailable JCA algorithm fails closed
        assertThrows(IllegalStateException.class, () -> Secp256k1Curve.hmac("NO-SUCH-MAC", testScalar(), testScalar()));
    }

    @Test
    @DisplayName("Given BIP-32 scalar boundaries and Bech32 bit padding, When validating scalars and digests, Then edge cases fail closed or pad deterministically")
    void verifiesBip32ScalarGuardsAndBech32Padding() {
        // Given / When / Then: BIP-32 scalar range guards & short scalar serialization
        assertThrows(IllegalStateException.class, () -> Bip32HdKeyEngine.validateMasterScalar(BigInteger.ZERO));
        assertThrows(IllegalStateException.class, () -> Bip32HdKeyEngine.validateMasterScalar(Secp256k1Curve.N));
        assertThrows(IllegalStateException.class, () -> Bip32HdKeyEngine.deriveChildScalar(Secp256k1Curve.N, BigInteger.ONE, 0));
        assertThrows(IllegalStateException.class, () -> Bip32HdKeyEngine.deriveChildScalar(Secp256k1Curve.N.subtract(BigInteger.ONE), BigInteger.ONE, 0));
        byte[] padded = Bip32HdKeyEngine.to32Bytes(BigInteger.ONE);
        assertEquals(32, padded.length);
        assertEquals(1, padded[31]);
        assertThrows(IllegalStateException.class, () -> Bip32HdKeyEngine.hmac("NO-SUCH-MAC", testScalar(), testScalar()));

        // Bech32 convertBits padding branch & unavailable digest algorithm
        assertArrayEquals(new byte[]{0, 4}, RealMultiChainAddressDeriver.convertBits(new byte[]{0x01}, 8, 5, true));
        assertArrayEquals(new byte[]{0}, RealMultiChainAddressDeriver.convertBits(new byte[]{0x01}, 8, 5, false));
        assertThrows(IllegalStateException.class, () -> RealMultiChainAddressDeriver.digest("NO-SUCH-DIGEST", new byte[0]));
    }
}
