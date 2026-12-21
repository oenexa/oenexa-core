package org.oenexa.wallet.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CryptoAddressGenerator Multi-Coin Unit Tests")
class CryptoAddressGeneratorTest {

    private static final Long TEST_USER_ID = 100001L;

    @Test
    @DisplayName("Should generate valid Bitcoin Native SegWit address starting with bc1q")
    void testBitcoinAddressGeneration() {
        String btcAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "BTC", "Bitcoin");
        assertNotNull(btcAddr);
        assertTrue(btcAddr.startsWith("bc1q"), "Bitcoin SegWit address must start with bc1q");
        assertEquals(42, btcAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(btcAddr, "Bitcoin"));
    }

    @Test
    @DisplayName("Should generate valid Ethereum EVM address starting with 0x")
    void testEthereumAddressGeneration() {
        String ethAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "ETH", "Ethereum");
        assertNotNull(ethAddr);
        assertTrue(ethAddr.startsWith("0x"));
        assertEquals(42, ethAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(ethAddr, "Ethereum"));
    }

    @Test
    @DisplayName("Should generate valid TRON address starting with T and 34 chars")
    void testTronAddressGeneration() {
        String trxAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "TRX", "Tron");
        assertNotNull(trxAddr);
        assertTrue(trxAddr.startsWith("T"));
        assertEquals(34, trxAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(trxAddr, "Tron"));

        String usdtTrc20 = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "USDT", "TRC20");
        assertTrue(usdtTrc20.startsWith("T"));
        assertEquals(34, usdtTrc20.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(usdtTrc20, "TRON"));
    }

    @Test
    @DisplayName("Should generate valid Solana Base58 address with 44 chars")
    void testSolanaAddressGeneration() {
        String solAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "SOL", "Solana");
        assertNotNull(solAddr);
        assertEquals(44, solAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(solAddr, "Solana"));
    }

    @Test
    @DisplayName("Should generate valid Ripple XRP address starting with r and destination tag")
    void testRippleAddressGeneration() {
        String xrpAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "XRP", "Ripple");
        assertNotNull(xrpAddr);
        assertTrue(xrpAddr.startsWith("r"), "Ripple address must start with r");
        assertEquals(34, xrpAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(xrpAddr, "Ripple"));

        String tag = CryptoAddressGenerator.generateAddressTag(TEST_USER_ID, "Ripple");
        assertNotNull(tag);
        assertEquals(6, tag.length());
        assertTrue(tag.matches("\\d{6}"), "Tag must be 6 digits");
    }

    @Test
    @DisplayName("Should generate valid Dogecoin address starting with D")
    void testDogecoinAddressGeneration() {
        String dogeAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "DOGE", "Dogecoin");
        assertNotNull(dogeAddr);
        assertTrue(dogeAddr.startsWith("D"), "Dogecoin address must start with D");
        assertEquals(34, dogeAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(dogeAddr, "Dogecoin"));
    }

    @Test
    @DisplayName("Should generate valid Cardano Shelley address starting with addr1")
    void testCardanoAddressGeneration() {
        String adaAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "ADA", "Cardano");
        assertNotNull(adaAddr);
        assertTrue(adaAddr.startsWith("addr1"), "Cardano address must start with addr1");
        assertEquals(59, adaAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(adaAddr, "Cardano"));
    }

    @Test
    @DisplayName("Should generate valid Polkadot address starting with 1")
    void testPolkadotAddressGeneration() {
        String dotAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "DOT", "Polkadot");
        assertNotNull(dotAddr);
        assertTrue(dotAddr.startsWith("1"), "Polkadot address must start with 1");
        assertEquals(47, dotAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(dotAddr, "Polkadot"));
    }

    @Test
    @DisplayName("Given an ML-DSA-65 public key, When an OENEXA address is derived, Then no synthetic user-derived native address is issued")
    void derivesOenexaAddressOnlyFromMlDsa65PublicKey() {
        // Given
        String publicKeyHex = "0x" + "00".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);

        // When
        String onxcAddr = CryptoAddressGenerator.deriveOenexaNativeAddress(publicKeyHex);

        // Then
        assertEquals(PqcWalletAddressVerifier.deriveCanonicalAddress(publicKeyHex), onxcAddr);
        assertEquals(66, onxcAddr.length(), "Oenexa 32-byte PQC address must be 66 characters");
        assertTrue(CryptoAddressGenerator.isValidAddress(onxcAddr, "OENEXA"));
        assertTrue(CryptoAddressGenerator.isValidAddress(onxcAddr, "ONXC"));
        assertThrows(IllegalStateException.class,
                () -> CryptoAddressGenerator.generateAddress(TEST_USER_ID, "ONXC", "OENEXA"));
    }

    @Test
    @DisplayName("Should generate valid Cosmos Hub address starting with cosmos1 and memo tag")
    void testCosmosAddressGeneration() {
        String atomAddr = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "ATOM", "Cosmos");
        assertNotNull(atomAddr);
        assertTrue(atomAddr.startsWith("cosmos1"), "Cosmos address must start with cosmos1");
        assertEquals(45, atomAddr.length());
        assertTrue(CryptoAddressGenerator.isValidAddress(atomAddr, "Cosmos"));

        String memo = CryptoAddressGenerator.generateAddressTag(TEST_USER_ID, "Cosmos");
        assertNotNull(memo);
        assertEquals(6, memo.length());
        assertTrue(memo.matches("\\d{6}"), "Memo tag must be 6 digits");
    }

    @Test
    @DisplayName("Should generate deterministic addresses for the same user and currency")
    void testDeterministicAddressGeneration() {
        String addr1 = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "BTC", "Bitcoin");
        String addr2 = CryptoAddressGenerator.generateAddress(TEST_USER_ID, "BTC", "Bitcoin");
        assertEquals(addr1, addr2, "Address generation must be strictly deterministic");

        String diffUserAddr = CryptoAddressGenerator.generateAddress(999999L, "BTC", "Bitcoin");
        assertNotEquals(addr1, diffUserAddr, "Different user must produce different address");
    }

    @Test
    @DisplayName("Should validate invalid addresses, default nulls, tx hashes, and digest errors across all chains")
    void testInvalidAddressValidation() {
        assertTrue(CryptoAddressGenerator.generateAddress(1L, null, null).startsWith("0x"));
        assertNull(CryptoAddressGenerator.generateAddressTag(null, null));
        assertNull(CryptoAddressGenerator.generateAddressTag(1L, "Ethereum"));
        assertTrue(CryptoAddressGenerator.generateTxHash(null).startsWith("0x"));
        assertTrue(CryptoAddressGenerator.generateTxHash("  ").startsWith("0x"));
        assertThrows(IllegalStateException.class, () -> CryptoAddressGenerator.digest(new byte[]{1}, "UNKNOWN-ALGO"));

        assertFalse(CryptoAddressGenerator.isValidAddress("not_an_address", "Ethereum"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x123", "Ethereum"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0xZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ", "Ethereum"));
        assertFalse(CryptoAddressGenerator.isValidAddress("T123", "Tron"));
        assertFalse(CryptoAddressGenerator.isValidAddress("bc1qinvalid!", "Bitcoin"));
        assertFalse(CryptoAddressGenerator.isValidAddress("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa", "Bitcoin") == false);
        assertFalse(CryptoAddressGenerator.isValidAddress("3J98t1WpEZ73CNmQviecrnyiWrnqRhWNLy", "Bitcoin") == false);
        assertFalse(CryptoAddressGenerator.isValidAddress("123", "Bitcoin"));
        assertFalse(CryptoAddressGenerator.isValidAddress(null, "Ethereum"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x71C8fb8613330f89Fb6222b10D0b1274F56E7801", ""));

        // Extended multi-chain validation edges
        assertFalse(CryptoAddressGenerator.isValidAddress("bad", "OENEXA"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x1234", "ONXC"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x" + "Z".repeat(40), "ONXC"));
        assertFalse(CryptoAddressGenerator.isValidAddress("xInvalid", "Ripple"));
        assertFalse(CryptoAddressGenerator.isValidAddress("rShort", "XRP"));
        assertFalse(CryptoAddressGenerator.isValidAddress("AInvalid", "Dogecoin"));
        assertFalse(CryptoAddressGenerator.isValidAddress("DShort", "DOGE"));
        assertFalse(CryptoAddressGenerator.isValidAddress("badaddr1", "Cardano"));
        assertFalse(CryptoAddressGenerator.isValidAddress("addr1short", "ADA"));
        assertFalse(CryptoAddressGenerator.isValidAddress("baddot", "Polkadot"));
        assertFalse(CryptoAddressGenerator.isValidAddress("1short", "DOT"));
        assertFalse(CryptoAddressGenerator.isValidAddress("badatom", "Cosmos"));
        assertFalse(CryptoAddressGenerator.isValidAddress("cosmos1short", "ATOM"));
        assertFalse(CryptoAddressGenerator.isValidAddress("badsol", "Solana"));
    }

    @Test
    @DisplayName("Given boundary network inputs, When native and legacy addresses are evaluated, Then invalid forms fail closed without changing valid-chain behavior")
    void rejectsNativeAndLegacyBoundaryInputs() {
        // Given
        String invalidBitcoinAddress = "x" + "1".repeat(33);
        String invalidEvmAddress = "z" + "a".repeat(41);
        String invalidSolanaAddress = "!" + "1".repeat(31);

        // When
        boolean nullNetworkIsNative = CryptoAddressGenerator.isOenexaNativeNetwork(null, null);
        boolean oenexaNetworkIsNative = CryptoAddressGenerator.isOenexaNativeNetwork(null, "OENEXA");
        String tonTag = CryptoAddressGenerator.generateAddressTag(null, "TON");
        String customPrefixHash = CryptoAddressGenerator.generateTxHash("tx_");

        // Then
        assertFalse(nullNetworkIsNative);
        assertTrue(oenexaNetworkIsNative);
        assertTrue(CryptoAddressGenerator.isOenexaNativeNetwork("ETH", "OENEXA_PQC"));
        assertTrue(CryptoAddressGenerator.isOenexaNativeNetwork(" onxc ", " oenexa "));
        assertFalse(CryptoAddressGenerator.isOenexaNativeNetwork("ETH", "NOTONXC"));
        assertNotNull(tonTag);
        assertTrue(tonTag.matches("\\d{6}"));
        assertFalse(CryptoAddressGenerator.isValidAddress(invalidBitcoinAddress, "Bitcoin"));
        assertFalse(CryptoAddressGenerator.isValidAddress(invalidEvmAddress, "Ethereum"));
        assertFalse(CryptoAddressGenerator.isValidAddress(invalidSolanaAddress, "Solana"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x" + "0".repeat(40), "ONXC"));
        assertTrue(customPrefixHash.startsWith("tx_"));
    }
}
