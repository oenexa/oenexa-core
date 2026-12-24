package org.oenexa.security.custody;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.custody.Bip32HdKeyEngine.ExtendedPrivateKey;
import org.oenexa.security.custody.RealEvmCustodySigner.Eip1559TxRequest;
import org.oenexa.security.custody.RealEvmCustodySigner.SignedEvmTx;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase CUSTODY-3 Keccak256, secp256k1 & Real EIP-1559 Custody Signer BDD Suite")
class RealEvmCustodySignerTest {

    private static final HexFormat HEX = HexFormat.of();

    @Test
    @DisplayName("Given empty and 'abc' inputs, When computing Keccak-256, Then matches official Ethereum Keccak-256 test vectors")
    void givenOfficialKeccakVectors_whenDigested_thenMatchesExactEthereumSpec() {
        assertEquals("c5d2460186f7233c927e7db2dcc703c0e500b653ca82273b7bfad8045d85a470",
                Keccak256.digestHex(new byte[0]));
        assertEquals("4e03657aea45a94fc7d47ba826c8d667c0d1e6e33a64a036ec44f58fa12d6c45",
                Keccak256.digestHex("abc".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    @DisplayName("Given official Ethereum private key 0x01, When deriving EIP-55 address, Then produces exact 0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf")
    void givenPrivateKeyOne_whenDerivingEvmAddress_thenMatchesOfficialEthereumVector() {
        // Official Ethereum vector: privkey = 1 -> pubkey = G -> address = 0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf
        byte[] privKeyOne = HEX.parseHex("0000000000000000000000000000000000000000000000000000000000000001");
        String address = RealEvmCustodySigner.deriveEvmAddress(privKeyOne);
        assertEquals("0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf", address);

        byte[] compressed = Secp256k1Curve.compressedPublicKey33(BigInteger.ONE);
        assertEquals(33, compressed.length);
        assertEquals((byte) 0x02, compressed[0]);
    }

    @Test
    @DisplayName("Given BIP-44 Ethereum HD key, When signing Sepolia EIP-1559 transaction, Then produces deterministic 0x02 raw tx and valid txHash")
    void givenBip44Key_whenSigningSepoliaEip1559Tx_thenProducesDeterministicRawTransaction() {
        // Given
        byte[] seed = HEX.parseHex("000102030405060708090a0b0c0d0e0f");
        try (ExtendedPrivateKey ethKey = Bip32HdKeyEngine.deriveBip44HardenedKey(seed, Bip32HdKeyEngine.COIN_TYPE_ETHEREUM, 0, 0)) {
            String derivedAddr = RealEvmCustodySigner.deriveEvmAddress(ethKey);
            assertTrue(derivedAddr.matches("^0x[0-9a-fA-F]{40}$"));

            Eip1559TxRequest txReq = new Eip1559TxRequest(
                    11155111L, // Ethereum Sepolia Testnet
                    0L,
                    BigInteger.valueOf(1_500_000_000L), // 1.5 gwei priority fee
                    BigInteger.valueOf(30_000_000_000L), // 30 gwei max fee
                    21_000L,
                    "0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf",
                    BigInteger.valueOf(1_000_000_000_000_000L), // 0.001 ETH
                    new byte[0]
            );

            // When: sign twice -> RFC 6979 deterministic
            SignedEvmTx s1 = RealEvmCustodySigner.signEip1559Transaction(ethKey.privateKeyCopy(), txReq);
            SignedEvmTx s2 = RealEvmCustodySigner.signEip1559Transaction(ethKey.privateKeyCopy(), txReq);

            // Then
            assertEquals(derivedAddr, s1.fromAddress());
            assertTrue(s1.signedRawTxHex().startsWith("0x02"));
            assertEquals(66, s1.txHash().length());
            assertEquals(s1.signedRawTxHex(), s2.signedRawTxHex());
            assertEquals(s1.txHash(), s2.txHash());
        }
    }
}
