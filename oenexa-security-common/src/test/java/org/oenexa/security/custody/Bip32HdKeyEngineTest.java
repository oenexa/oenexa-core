package org.oenexa.security.custody;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.custody.Bip32HdKeyEngine.ExtendedPrivateKey;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;

import java.security.KeyPair;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase CUSTODY-1 Bip32HdKeyEngine Official Test Vector & PQC Sealing BDD Suite")
class Bip32HdKeyEngineTest {

    private static final HexFormat HEX = HexFormat.of();

    @Test
    @DisplayName("Given official BIP-32 Test Vector 1 seed, When deriving m and m/0', Then matches official BIP-32 private key and chain code exactly")
    void givenBip32Vector1_whenDerivingMasterAndHardenedChild_thenMatchesOfficialSpec() {
        // Official BIP-32 Test Vector 1: seed = 000102030405060708090a0b0c0d0e0f
        byte[] seed = HEX.parseHex("000102030405060708090a0b0c0d0e0f");

        try (ExtendedPrivateKey master = Bip32HdKeyEngine.deriveMasterKey(seed);
             ExtendedPrivateKey child0h = Bip32HdKeyEngine.deriveHardenedChild(master, 0)) {

            // Official BIP-32 Vector 1 master (m)
            assertEquals("e8f32e723decf4051aefac8e2c93c9c5b214313817cdb01a1494b917c8436b35", master.privateKeyHex());
            assertEquals("873dff81c02f525623fd1fe5167eac3a55a049de3d314bb42ee227ffed37d508", master.chainCodeHex());
            assertEquals(0, master.depth());

            // Official BIP-32 Vector 1 child (m/0')
            assertEquals("edb2e14f9ee77d26dd93b4ecede8d16ed408ce149b6cd80b0715a2d911a0afea", child0h.privateKeyHex());
            assertEquals("47fdacbd0f1097043b78c63c20c34ef4ed9a111d980047ad16282c7ae6236141", child0h.chainCodeHex());
            assertEquals(1, child0h.depth());
            assertEquals(Bip32HdKeyEngine.HARDENED_OFFSET, child0h.childIndex());
        }
    }

    @Test
    @DisplayName("Given random master seed, When sealed with ML-KEM-768 and derived across BTC/ETH/SOL paths, Then produces distinct spendable keys and zeroizes on close")
    void givenRandomSeed_whenSealedAndDerivedAcrossChains_thenIsolatesKeysAndZeroizes() {
        // Given
        byte[] seed = Bip32HdKeyEngine.generateRandomSeed();
        KeyPair kemKp = MlKem768EnvelopeCipher.generateKeyPair();

        // When: seal & unseal master seed with ML-KEM-768
        SealedEnvelope sealed = Bip32HdKeyEngine.sealMasterSeed(kemKp.getPublic(), seed, "custody-vault:primary");
        byte[] unsealed = Bip32HdKeyEngine.unsealMasterSeed(kemKp.getPrivate(), sealed, "custody-vault:primary");
        assertArrayEquals(seed, unsealed);

        // Derive distinct chain keys
        ExtendedPrivateKey btcKey = Bip32HdKeyEngine.deriveBip44HardenedKey(unsealed, Bip32HdKeyEngine.COIN_TYPE_BITCOIN, 0, 0);
        ExtendedPrivateKey ethKey = Bip32HdKeyEngine.deriveBip44HardenedKey(unsealed, Bip32HdKeyEngine.COIN_TYPE_ETHEREUM, 0, 0);
        ExtendedPrivateKey solKey = Bip32HdKeyEngine.deriveBip44HardenedKey(unsealed, Bip32HdKeyEngine.COIN_TYPE_SOLANA, 0, 0);

        assertNotEquals(btcKey.privateKeyHex(), ethKey.privateKeyHex());
        assertNotEquals(ethKey.privateKeyHex(), solKey.privateKeyHex());
        assertEquals(4, btcKey.depth());

        // Zeroization on close
        btcKey.close();
        ethKey.close();
        solKey.close();
        assertEquals("0".repeat(64), btcKey.privateKeyHex());
        assertEquals("0".repeat(64), btcKey.chainCodeHex());

        // Validation guards
        assertThrows(IllegalArgumentException.class, () -> Bip32HdKeyEngine.deriveMasterKey(new byte[8]));
        assertThrows(IllegalArgumentException.class, () -> Bip32HdKeyEngine.deriveHardenedChild(null, 0));
        assertThrows(IllegalArgumentException.class, () -> Bip32HdKeyEngine.deriveBip44HardenedKey(seed, -1, 0, 0));
    }
}
