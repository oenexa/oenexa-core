package org.oenexa.security.custody;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HexFormat;
import java.util.List;

/**
 * Real Bitcoin BIP-143 SegWit v0 (P2WPKH) raw transaction signer for OENEXA Custody (Phase CUSTODY-3).
 * Produces canonical low-S DER signatures with {@code SIGHASH_ALL (0x01)} and full SegWit v0 wire
 * serialization ready for Bitcoin Core {@code sendrawtransaction}.
 */
public final class RealBitcoinSegWitSigner {

    private static final int TX_VERSION = 2;
    private static final int DEFAULT_SEQUENCE = 0xFFFFFFFE;
    private static final byte SIGHASH_ALL = 0x01;

    public record UtxoInput(String txidHex, int vout, long valueSats) {}

    public record TxOutput(long valueSats, byte[] scriptPubKey) {}

    public record SignedBitcoinTx(String txidHex, String rawHex) {}

    private RealBitcoinSegWitSigner() {
    }

    /**
     * Builds a standard P2WPKH scriptPubKey: {@code OP_0 (0x00) PUSH20 (0x14) <20-byte HASH160>}.
     */
    public static byte[] p2wpkhScriptPubKey(byte[] pubKeyHash20) {
        if (pubKeyHash20 == null || pubKeyHash20.length != 20) {
            throw new IllegalArgumentException("pubKeyHash20 must be 20 bytes");
        }
        byte[] script = new byte[22];
        script[0] = 0x00;
        script[1] = 0x14;
        System.arraycopy(pubKeyHash20, 0, script, 2, 20);
        return script;
    }

    /**
     * Signs a single-signer P2WPKH SegWit v0 transaction using BIP-143 preimages and RFC 6979 deterministic ECDSA.
     */
    public static SignedBitcoinTx signP2wpkhTransaction(
            byte[] privateKey32,
            List<UtxoInput> inputs,
            List<TxOutput> outputs,
            int lockTime
    ) {
        if (privateKey32 == null || privateKey32.length != 32) {
            throw new IllegalArgumentException("privateKey32 must be 32 bytes");
        }
        if (inputs == null || inputs.isEmpty() || outputs == null || outputs.isEmpty()) {
            throw new IllegalArgumentException("inputs and outputs must not be empty");
        }

        byte[] compressedPub = Secp256k1Curve.compressedPublicKey33(new BigInteger(1, privateKey32));
        byte[] pubKeyHash20 = RealMultiChainAddressDeriver.hash160(compressedPub);
        byte[] scriptCode = buildP2wpkhScriptCode(pubKeyHash20);

        byte[] hashPrevouts = RealMultiChainAddressDeriver.doubleSha256(serializePrevouts(inputs));
        byte[] hashSequence = RealMultiChainAddressDeriver.doubleSha256(serializeSequences(inputs));
        byte[] hashOutputs = RealMultiChainAddressDeriver.doubleSha256(serializeOutputs(outputs));

        // Legacy (non-witness) serialization for canonical txid computation
        ByteArrayOutputStream legacy = new ByteArrayOutputStream();
        writeInt32LE(legacy, TX_VERSION);
        writeVarInt(legacy, inputs.size());
        for (UtxoInput in : inputs) {
            writeReversedTxid(legacy, in.txidHex());
            writeInt32LE(legacy, in.vout());
            legacy.write(0x00); // empty scriptSig for native SegWit
            writeInt32LE(legacy, DEFAULT_SEQUENCE);
        }
        writeVarInt(legacy, outputs.size());
        for (TxOutput out : outputs) {
            writeInt64LE(legacy, out.valueSats());
            writeVarInt(legacy, out.scriptPubKey().length);
            legacy.writeBytes(out.scriptPubKey());
        }
        writeInt32LE(legacy, lockTime);
        byte[] txidBytes = reverseBytes(RealMultiChainAddressDeriver.doubleSha256(legacy.toByteArray()));

        // Full SegWit v0 wire serialization
        ByteArrayOutputStream segwit = new ByteArrayOutputStream();
        writeInt32LE(segwit, TX_VERSION);
        segwit.write(0x00); // SegWit marker
        segwit.write(0x01); // SegWit flag
        writeVarInt(segwit, inputs.size());
        for (UtxoInput in : inputs) {
            writeReversedTxid(segwit, in.txidHex());
            writeInt32LE(segwit, in.vout());
            segwit.write(0x00);
            writeInt32LE(segwit, DEFAULT_SEQUENCE);
        }
        writeVarInt(segwit, outputs.size());
        for (TxOutput out : outputs) {
            writeInt64LE(segwit, out.valueSats());
            writeVarInt(segwit, out.scriptPubKey().length);
            segwit.writeBytes(out.scriptPubKey());
        }

        // Witness stack per input: [DER_sig || SIGHASH_ALL, compressedPubKey33]
        for (UtxoInput in : inputs) {
            ByteArrayOutputStream preimage = new ByteArrayOutputStream();
            writeInt32LE(preimage, TX_VERSION);
            preimage.writeBytes(hashPrevouts);
            preimage.writeBytes(hashSequence);
            writeReversedTxid(preimage, in.txidHex());
            writeInt32LE(preimage, in.vout());
            writeVarInt(preimage, scriptCode.length);
            preimage.writeBytes(scriptCode);
            writeInt64LE(preimage, in.valueSats());
            writeInt32LE(preimage, DEFAULT_SEQUENCE);
            preimage.writeBytes(hashOutputs);
            writeInt32LE(preimage, lockTime);
            writeInt32LE(preimage, SIGHASH_ALL & 0xFF);

            byte[] sighash = RealMultiChainAddressDeriver.doubleSha256(preimage.toByteArray());
            Secp256k1Curve.EcdsaSignature sig = Secp256k1Curve.signDeterministic(privateKey32, sighash);
            byte[] derSig = encodeDerWithSighash(sig.r(), sig.s(), SIGHASH_ALL);

            segwit.write(0x02); // 2 witness items
            writeVarInt(segwit, derSig.length);
            segwit.writeBytes(derSig);
            writeVarInt(segwit, compressedPub.length);
            segwit.writeBytes(compressedPub);
        }
        writeInt32LE(segwit, lockTime);

        return new SignedBitcoinTx(
                HexFormat.of().formatHex(txidBytes),
                HexFormat.of().formatHex(segwit.toByteArray())
        );
    }

    private static byte[] buildP2wpkhScriptCode(byte[] pubKeyHash20) {
        byte[] scriptCode = new byte[25];
        scriptCode[0] = 0x76; // OP_DUP
        scriptCode[1] = (byte) 0xa9; // OP_HASH160
        scriptCode[2] = 0x14; // PUSH 20
        System.arraycopy(pubKeyHash20, 0, scriptCode, 3, 20);
        scriptCode[23] = (byte) 0x88; // OP_EQUALVERIFY
        scriptCode[24] = (byte) 0xac; // OP_CHECKSIG
        return scriptCode;
    }

    private static byte[] encodeDerWithSighash(BigInteger r, BigInteger s, byte sighashType) {
        byte[] rBytes = r.toByteArray();
        byte[] sBytes = s.toByteArray();
        ByteArrayOutputStream seq = new ByteArrayOutputStream();
        seq.write(0x02);
        seq.write(rBytes.length);
        seq.writeBytes(rBytes);
        seq.write(0x02);
        seq.write(sBytes.length);
        seq.writeBytes(sBytes);
        byte[] seqBytes = seq.toByteArray();

        ByteArrayOutputStream der = new ByteArrayOutputStream(seqBytes.length + 3);
        der.write(0x30);
        der.write(seqBytes.length);
        der.writeBytes(seqBytes);
        der.write(sighashType);
        return der.toByteArray();
    }

    private static byte[] serializePrevouts(List<UtxoInput> inputs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (UtxoInput in : inputs) {
            writeReversedTxid(out, in.txidHex());
            writeInt32LE(out, in.vout());
        }
        return out.toByteArray();
    }

    private static byte[] serializeSequences(List<UtxoInput> inputs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < inputs.size(); i++) {
            writeInt32LE(out, DEFAULT_SEQUENCE);
        }
        return out.toByteArray();
    }

    private static byte[] serializeOutputs(List<TxOutput> outputs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (TxOutput o : outputs) {
            writeInt64LE(out, o.valueSats());
            writeVarInt(out, o.scriptPubKey().length);
            out.writeBytes(o.scriptPubKey());
        }
        return out.toByteArray();
    }

    private static void writeReversedTxid(ByteArrayOutputStream out, String txidHex) {
        byte[] raw = HexFormat.of().parseHex(txidHex);
        if (raw.length != 32) {
            throw new IllegalArgumentException("UTXO txid must be 32 bytes (64 hex chars)");
        }
        out.writeBytes(reverseBytes(raw));
    }

    private static byte[] reverseBytes(byte[] in) {
        byte[] out = new byte[in.length];
        for (int i = 0; i < in.length; i++) {
            out[i] = in[in.length - 1 - i];
        }
        return out;
    }

    private static void writeInt32LE(ByteArrayOutputStream out, int val) {
        byte[] b = new byte[4];
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putInt(val);
        out.writeBytes(b);
    }

    private static void writeInt64LE(ByteArrayOutputStream out, long val) {
        byte[] b = new byte[8];
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).putLong(val);
        out.writeBytes(b);
    }

    private static void writeVarInt(ByteArrayOutputStream out, int val) {
        if (val < 0xfd) {
            out.write(val);
        } else if (val <= 0xffff) {
            out.write(0xfd);
            out.write(val & 0xff);
            out.write((val >> 8) & 0xff);
        } else {
            out.write(0xfe);
            writeInt32LE(out, val);
        }
    }
}
