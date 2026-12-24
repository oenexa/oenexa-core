package org.oenexa.security.custody;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.TxOutput;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.UtxoInput;
import org.oenexa.security.custody.RealEvmCustodySigner.Eip1559TxRequest;

import java.math.BigInteger;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CUSTODY-4: ML-KEM-768 + HSM CustodyKeyVaultSpi End-to-End Multi-Chain Signing")
class CustodyKeyVaultTest {

    private static final byte[] TEST_MASTER_SEED = HexFormat.of().parseHex(
            "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f");

    @Test
    @DisplayName("Given an ML-KEM-768 sealed master seed, when deriving & signing Sepolia EIP-1559 and Bitcoin Testnet SegWit txs, then valid raw txs are produced and child keys zeroized")
    void givenSealedMasterSeed_whenDerivingAndSigningMultiChain_thenSucceedsAndZeroizesKeys() {
        MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
        int version = vault.registerKey("oenexa-testnet-master-key");
        assertEquals(1, version);

        SealedSeedEnvelope envelope = vault.sealMasterSeed("oenexa-testnet-master-key", TEST_MASTER_SEED);
        assertEquals(MlKemCustodyKeyVault.ALGORITHM, envelope.algorithm());

        // 1. Sepolia EIP-1559 signing via SLIP-0044 ETH (coinType=60)
        AtomicReference<Bip32HdKeyEngine.ExtendedPrivateKey> leakedRef = new AtomicReference<>();
        var signedEvm = vault.deriveAndExecute(envelope, Bip32HdKeyEngine.COIN_TYPE_ETHEREUM, 0, 0, childKey -> {
            leakedRef.set(childKey);
            byte[] priv = childKey.privateKeyCopy();
            return RealEvmCustodySigner.signEip1559Transaction(priv, new Eip1559TxRequest(
                    11155111L, // Sepolia chainId
                    0L,
                    BigInteger.valueOf(1_000_000_000L),
                    BigInteger.valueOf(20_000_000_000L),
                    21_000L,
                    "0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf",
                    BigInteger.valueOf(1_000_000_000_000_000L),
                    new byte[0]
            ));
        });

        assertTrue(signedEvm.fromAddress().startsWith("0x"));
        assertTrue(signedEvm.signedRawTxHex().startsWith("0x02"));
        // Verify child key was zeroized upon exiting deriveAndExecute
        assertArrayEquals(new byte[32], leakedRef.get().privateKeyCopy());

        // 2. Bitcoin Testnet Bech32 + SegWit v0 signing via SLIP-0044 BTC (coinType=0)
        var signedBtc = vault.deriveAndExecute(envelope, Bip32HdKeyEngine.COIN_TYPE_BITCOIN, 0, 0, childKey -> {
            byte[] priv = childKey.privateKeyCopy();
            String btcTestnetAddr = RealMultiChainAddressDeriver.deriveBitcoinBech32Address(priv, true);
            assertTrue(btcTestnetAddr.startsWith("tb1q"));
            byte[] recipientHash = RealMultiChainAddressDeriver.hash160(
                    Secp256k1Curve.compressedPublicKey33(new BigInteger(1, priv)));
            return RealBitcoinSegWitSigner.signP2wpkhTransaction(
                    priv,
                    List.of(new UtxoInput("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", 1, 50_000L)),
                    List.of(new TxOutput(49_000L, RealBitcoinSegWitSigner.p2wpkhScriptPubKey(recipientHash))),
                    0
            );
        });
        assertTrue(signedBtc.rawHex().startsWith("020000000001"));
    }

    @Test
    @DisplayName("Given a tampered envelope or mismatched keyId, when unsealing master seed, then SecurityException is thrown fail-closed")
    void givenTamperedEnvelope_whenUnsealing_thenFailsClosed() {
        MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
        vault.registerKey("key-a");
        vault.registerKey("key-b");
        SealedSeedEnvelope envelope = vault.sealMasterSeed("key-a", TEST_MASTER_SEED);

        // Tamper ciphertext
        byte[] corrupted = envelope.ciphertext();
        corrupted[corrupted.length - 1] ^= 0xFF;
        SealedSeedEnvelope tampered = new SealedSeedEnvelope(
                envelope.keyId(), envelope.keyVersion(), envelope.provider(),
                envelope.algorithm(), corrupted, envelope.sealedAt());
        assertThrows(SecurityException.class, () -> vault.unsealMasterSeed(tampered));

        // Wrong keyId binding
        SealedSeedEnvelope wrongKey = new SealedSeedEnvelope(
                "key-b", 1, envelope.provider(),
                envelope.algorithm(), envelope.ciphertext(), envelope.sealedAt());
        assertThrows(SecurityException.class, () -> vault.unsealMasterSeed(wrongKey));
    }
}
