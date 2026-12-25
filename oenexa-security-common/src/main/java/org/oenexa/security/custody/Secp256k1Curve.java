package org.oenexa.security.custody;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Pure Java 25 secp256k1 elliptic curve arithmetic and RFC 6979 deterministic ECDSA signing
 * with canonical low-S normalization and Ethereum recovery ID (yParity).
 */
public final class Secp256k1Curve {

    public static final BigInteger P = new BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2F", 16);
    public static final BigInteger N = new BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141", 16);
    public static final BigInteger HALF_N = N.shiftRight(1);
    public static final BigInteger GX = new BigInteger("79BE667EF9DCBBAC55A06295CE870B07029BFCDB2DCE28D959F2815B16F81798", 16);
    public static final BigInteger GY = new BigInteger("483ADA7726A3C4655DA4FBFC0E1108A8FD17B448A68554199C47D08FFB10D4B8", 16);

    public record Point(BigInteger x, BigInteger y, boolean infinity) {
        static final Point INFINITY = new Point(BigInteger.ZERO, BigInteger.ZERO, true);
    }

    public record EcdsaSignature(BigInteger r, BigInteger s, int yParity) {}

    private static final Point G = new Point(GX, GY, false);

    private Secp256k1Curve() {
    }

    public static Point scalarMultiplyG(BigInteger privateKey) {
        if (privateKey == null || privateKey.signum() <= 0 || privateKey.compareTo(N) >= 0) {
            throw new IllegalArgumentException("secp256k1 private key must be in [1, N-1]");
        }
        return scalarMultiply(G, privateKey);
    }

    public static byte[] uncompressedPublicKey64(BigInteger privateKey) {
        Point pub = scalarMultiplyG(privateKey);
        byte[] out = new byte[64];
        copyUnsigned32(pub.x(), out, 0);
        copyUnsigned32(pub.y(), out, 32);
        return out;
    }

    public static byte[] compressedPublicKey33(BigInteger privateKey) {
        Point pub = scalarMultiplyG(privateKey);
        byte[] out = new byte[33];
        out[0] = pub.y().testBit(0) ? (byte) 0x03 : (byte) 0x02;
        copyUnsigned32(pub.x(), out, 1);
        return out;
    }

    @FunctionalInterface
    interface HmacFunction {
        byte[] apply(byte[] key, byte[] data);
    }

    /**
     * Signs a 32-byte message hash deterministically (RFC 6979 HMAC-SHA256) with low-S enforcement
     * and exact Ethereum yParity (0 or 1).
     */
    public static EcdsaSignature signDeterministic(byte[] privateKey32, byte[] msgHash32) {
        return signDeterministic(privateKey32, msgHash32, Secp256k1Curve::hmacSha256);
    }

    static EcdsaSignature signDeterministic(byte[] privateKey32, byte[] msgHash32, HmacFunction hmac) {
        if (privateKey32 == null || privateKey32.length != 32 || msgHash32 == null || msgHash32.length != 32) {
            throw new IllegalArgumentException("privateKey32 and msgHash32 must each be 32 bytes");
        }
        BigInteger d = new BigInteger(1, privateKey32);
        if (d.signum() <= 0 || d.compareTo(N) >= 0) {
            throw new IllegalArgumentException("secp256k1 private key out of range");
        }
        BigInteger z = new BigInteger(1, msgHash32);

        // RFC 6979 deterministic nonce k (HMAC-SHA256)
        byte[] v = new byte[32];
        Arrays.fill(v, (byte) 0x01);
        byte[] kKey = new byte[32];

        kKey = hmac.apply(kKey, concat(v, new byte[]{0x00}, privateKey32, msgHash32));
        v = hmac.apply(kKey, v);
        kKey = hmac.apply(kKey, concat(v, new byte[]{0x01}, privateKey32, msgHash32));
        v = hmac.apply(kKey, v);

        while (true) {
            v = hmac.apply(kKey, v);
            BigInteger k = new BigInteger(1, v);
            if (k.signum() > 0 && k.compareTo(N) < 0) {
                Point rPoint = scalarMultiply(G, k);
                BigInteger r = rPoint.x().mod(N);
                if (r.signum() != 0) {
                    BigInteger s = k.modInverse(N).multiply(z.add(r.multiply(d))).mod(N);
                    if (s.signum() != 0) {
                        int yParity = rPoint.y().testBit(0) ? 1 : 0;
                        if (s.compareTo(HALF_N) > 0) {
                            s = N.subtract(s);
                            yParity ^= 1;
                        }
                        return new EcdsaSignature(r, s, yParity);
                    }
                }
            }
            kKey = hmac.apply(kKey, concat(v, new byte[]{0x00}));
            v = hmac.apply(kKey, v);
        }
    }

    private static Point scalarMultiply(Point base, BigInteger scalar) {
        Point result = Point.INFINITY;
        Point addend = base;
        int bitLen = scalar.bitLength();
        for (int i = 0; i < bitLen; i++) {
            if (scalar.testBit(i)) {
                result = add(result, addend);
            }
            addend = doublePoint(addend);
        }
        return result;
    }

    static Point doublePoint(Point pt) {
        if (pt.infinity() || pt.y().signum() == 0) {
            return Point.INFINITY;
        }
        BigInteger num = pt.x().multiply(pt.x()).multiply(BigInteger.valueOf(3)).mod(P);
        BigInteger den = pt.y().shiftLeft(1).mod(P);
        BigInteger lambda = num.multiply(den.modInverse(P)).mod(P);
        BigInteger rx = lambda.multiply(lambda).subtract(pt.x().shiftLeft(1)).mod(P);
        BigInteger ry = lambda.multiply(pt.x().subtract(rx)).subtract(pt.y()).mod(P);
        return new Point(rx, ry, false);
    }

    static Point add(Point p1, Point p2) {
        if (p1.infinity()) return p2;
        if (p2.infinity()) return p1;
        if (p1.x().equals(p2.x())) {
            if (p1.y().equals(p2.y())) {
                return doublePoint(p1);
            }
            return Point.INFINITY;
        }
        BigInteger num = p2.y().subtract(p1.y()).mod(P);
        BigInteger den = p2.x().subtract(p1.x()).mod(P);
        BigInteger lambda = num.multiply(den.modInverse(P)).mod(P);
        BigInteger rx = lambda.multiply(lambda).subtract(p1.x()).subtract(p2.x()).mod(P);
        BigInteger ry = lambda.multiply(p1.x().subtract(rx)).subtract(p1.y()).mod(P);
        return new Point(rx, ry, false);
    }

    static void copyUnsigned32(BigInteger val, byte[] dest, int destPos) {
        byte[] raw = val.toByteArray();
        if (raw.length == 32) {
            System.arraycopy(raw, 0, dest, destPos, 32);
        } else if (raw.length > 32) {
            System.arraycopy(raw, raw.length - 32, dest, destPos, 32);
        } else {
            System.arraycopy(raw, 0, dest, destPos + (32 - raw.length), raw.length);
        }
    }

    private static byte[] hmacSha256(byte[] key, byte[] data) {
        return hmac("HmacSHA256", key, data);
    }

    static byte[] hmac(String algorithm, byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key, algorithm));
            return mac.doFinal(data);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(algorithm + " unavailable", ex);
        }
    }

    private static byte[] concat(byte[]... arrays) {
        int len = 0;
        for (byte[] a : arrays) len += a.length;
        byte[] out = new byte[len];
        int pos = 0;
        for (byte[] a : arrays) {
            System.arraycopy(a, 0, out, pos, a.length);
            pos += a.length;
        }
        return out;
    }
}
