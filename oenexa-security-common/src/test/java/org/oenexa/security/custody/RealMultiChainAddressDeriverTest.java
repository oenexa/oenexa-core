package org.oenexa.security.custody;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CUSTODY-3: Real Multi-Chain Address Deriver (BTC/TRX/SOL/EVM) & Bitcoin SegWit v0 Signer")
class RealMultiChainAddressDeriverTest {

    private static final byte[] SECP256K1_PRIVKEY_ONE = HexFormat.of().parseHex(
            "0000000000000000000000000000000000000000000000000000000000000001");

    @Test
    @DisplayName("Given official RIPEMD-160 test vectors, when hashed, then exact standard digests are produced")
    void givenRipemd160Vectors_whenHashed_thenMatchesStandard() {
        assertEquals("9c1185a5c5e9fc54612808977ee8f548b2258d31",
                HexFormat.of().formatHex(Ripemd160.hash(new byte[0])));
        assertEquals("8eb208f7e05d987a9b044a8e98c6b087f15a0bfc",
                HexFormat.of().formatHex(Ripemd160.hash("abc".getBytes(StandardCharsets.UTF_8))));
    }

    @Test
    @DisplayName("Given secp256k1 private key 1, when Bitcoin Bech32 P2WPKH addresses are derived, then exact BIP-173 generator vectors match")
    void givenPrivateKeyOne_whenDerivingBitcoinBech32_thenMatchesOfficialBip173Vectors() {
        String mainnet = RealMultiChainAddressDeriver.deriveBitcoinBech32Address(SECP256K1_PRIVKEY_ONE, false);
        String testnet = RealMultiChainAddressDeriver.deriveBitcoinBech32Address(SECP256K1_PRIVKEY_ONE, true);

        assertEquals("bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4", mainnet);
        assertEquals("tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx", testnet);
    }

    @Test
    @DisplayName("Given RFC 8032 Ed25519 Test Vector 1 seed, when Solana public key & Base58 address are derived, then exact RFC 8032 pubkey matches")
    void givenRfc8032Vector1Seed_whenDerivingSolanaAddress_thenMatchesRfc8032PublicKey() {
        byte[] seed = HexFormat.of().parseHex(
                "9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60");

        byte[] pubKey = RealMultiChainAddressDeriver.deriveEd25519PublicKey(seed);
        String solanaAddress = RealMultiChainAddressDeriver.deriveSolanaAddress(seed);

        assertEquals("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a",
                HexFormat.of().formatHex(pubKey));
        assertEquals(RealMultiChainAddressDeriver.encodeBase58(pubKey), solanaAddress);
        assertTrue(solanaAddress.length() >= 32 && solanaAddress.length() <= 44);
    }

    @Test
    @DisplayName("Given secp256k1 private key 1, when Tron and EVM addresses are derived, then valid Base58Check T-address and EIP-55 0x-address are produced")
    void givenPrivateKeyOne_whenDerivingTronAndEvm_thenValidAddressesProduced() {
        String tron = RealMultiChainAddressDeriver.deriveTronAddress(SECP256K1_PRIVKEY_ONE);
        String evm = RealMultiChainAddressDeriver.deriveEvmAddress(SECP256K1_PRIVKEY_ONE);

        assertTrue(tron.startsWith("T"), "Tron address must start with T");
        assertEquals(34, tron.length());
        assertEquals("0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf", evm);
    }

    @Test
    @DisplayName("Given a Bitcoin P2WPKH UTXO and recipient output, when signed with BIP-143 SegWit v0 signer, then deterministic SegWit wire transaction is produced")
    void givenBitcoinP2wpkhUtxo_whenSigned_thenProducesDeterministicSegWitRawTx() {
        byte[] recipientHash = RealMultiChainAddressDeriver.hash160(
                Secp256k1Curve.compressedPublicKey33(java.math.BigInteger.ONE));
        byte[] scriptPubKey = RealBitcoinSegWitSigner.p2wpkhScriptPubKey(recipientHash);

        var input = new RealBitcoinSegWitSigner.UtxoInput(
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", 0, 100_000L);
        var output = new RealBitcoinSegWitSigner.TxOutput(99_000L, scriptPubKey);

        var signed1 = RealBitcoinSegWitSigner.signP2wpkhTransaction(
                SECP256K1_PRIVKEY_ONE, List.of(input), List.of(output), 0);
        var signed2 = RealBitcoinSegWitSigner.signP2wpkhTransaction(
                SECP256K1_PRIVKEY_ONE, List.of(input), List.of(output), 0);

        assertEquals(signed1.rawHex(), signed2.rawHex(), "RFC 6979 SegWit signing must be deterministic");
        assertEquals(signed1.txidHex(), signed2.txidHex());
        assertEquals(64, signed1.txidHex().length());
        // Version 2 LE (02000000) + SegWit marker/flag (0001)
        assertTrue(signed1.rawHex().startsWith("020000000001"));
    }
}
