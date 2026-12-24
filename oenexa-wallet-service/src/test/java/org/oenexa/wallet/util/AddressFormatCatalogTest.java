package org.oenexa.wallet.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AddressFormatCatalogTest {

    private static final String BUNDLED = "/address-formats.json";

    @Test
    @DisplayName("Given an external address catalog, When it drops native alias protections, Then startup fails closed")
    void preventsWeakeningOfBundledNativePolicy(@TempDir Path tempDir) throws IOException {
        // Given
        String catalog;
        try (var bundled = AddressFormatCatalog.class.getResourceAsStream(BUNDLED)) {
            assertNotNull(bundled);
            catalog = new String(bundled.readAllBytes(), StandardCharsets.UTF_8);
        }
        Path config = tempDir.resolve("catalog.json");
        Files.writeString(config, catalog);

        // When
        var override = AddressFormatCatalog.load(config.toString(), "unavailable", BUNDLED);
        var fallback = AddressFormatCatalog.load(" ", config.toString(), BUNDLED);

        // Then
        assertEquals(override, fallback);
        assertEquals(AddressFormatCatalog.load(null, null, BUNDLED), override);
        for (String invalid : List.of(
                catalog.replace("\"OENEXA_PQC\":", "\"UNRECOGNIZED\":"),
                catalog.replace("\"OENEXA_SHIELDED\"", "\"REMOVED\""),
                catalog.replace("\"ONXC\"", "\"REMOVED\""),
                catalog.replace("\"exactMatchOnly\": true", "\"exactMatchOnly\": false"),
                catalog.replace("\"EVM\":", "\"UNRECOGNIZED\":"))) {
            Files.writeString(config, invalid);
            assertThrows(IllegalStateException.class, () -> AddressFormatCatalog.load(config.toString(), null, BUNDLED));
        }
    }

    @Test
    @DisplayName("Given a missing catalog file, When loading an explicit override or required resource, Then invalid configurations are rejected")
    void requiresReadablePolicy(@TempDir Path tempDir) {
        // Given
        String missing = tempDir.resolve("absent.json").toString();

        // When
        var unavailable = assertThrows(IllegalStateException.class, () -> AddressFormatCatalog.load(missing, null, BUNDLED));
        var missingResource = assertThrows(IllegalStateException.class, () -> AddressFormatCatalog.load(null, null, "/missing.json"));

        // Then
        assertInstanceOf(IOException.class, unavailable.getCause());
        assertTrue(missingResource.getMessage().contains("Missing classpath resource"));
        assertEquals(AddressFormatCatalog.load(null, null, BUNDLED), AddressFormatCatalog.load(null, " ", BUNDLED));
    }

    @Test
    @DisplayName("Given native and unknown format keys, When resolved, Then native hash encoding is forbidden and unknown keys retain the EVM default")
    void distinguishesNativeFromUnknownFormats() {
        // Given
        var nativeFormat = AddressFormat.OENEXA_PQC;

        // When
        var sameFormat = AddressFormat.of(" oenexa_pqc ");
        var unknown = AddressFormat.of("unsupported");

        // Then
        assertEquals(AddressFormat.DEFAULT_FORMAT_KEY, unknown.key());
        assertTrue(AddressFormatCatalog.findSpec(null).isEmpty());
        assertTrue(AddressFormatCatalog.findSpec("  ").isEmpty());
        assertEquals(nativeFormat, sameFormat);
        assertTrue(nativeFormat.equals(nativeFormat));
        assertNotEquals(nativeFormat, nativeFormat.toString());
        assertNotEquals(nativeFormat, unknown);
        assertEquals(nativeFormat.hashCode(), sameFormat.hashCode());
        assertEquals(AddressFormat.PQC_FORMAT_KEY, nativeFormat.toString());
        assertFalse(nativeFormat.isTagRequired());
        assertThrows(IllegalStateException.class, () -> nativeFormat.encodeFromHash(new byte[32]));
        assertFalse(CryptoAddressGenerator.isValidAddress(" ", "ONXC"));
        assertFalse(CryptoAddressGenerator.isValidAddress("0x" + "0".repeat(64), null));
        assertFalse(unknown.isValid("0x" + "a".repeat(41)));
    }

    @Test
    @ResourceLock(Resources.SYSTEM_PROPERTIES)
    @DisplayName("Given distinct configured derivation salts, When legacy addresses are generated, Then the salt changes the result without enabling native generation")
    void configuredSaltNeverEnablesNativeGeneration() {
        // Given
        String property = "OENEXA_ADDRESS_DERIVATION_SALT";
        String previousValue = System.getProperty(property);
        try {
            // When
            System.setProperty(property, " ");
            String inherited = CryptoAddressGenerator.generateAddress(42L, "ETH", "Ethereum");
            System.setProperty(property, "test-configuration-a");
            String first = CryptoAddressGenerator.generateAddress(42L, "ETH", "Ethereum");
            System.setProperty(property, "test-configuration-b");
            String second = CryptoAddressGenerator.generateAddress(42L, "ETH", "Ethereum");

            // Then
            assertTrue(CryptoAddressGenerator.isValidAddress(inherited, "Ethereum"));
            assertNotEquals(first, second);
            assertThrows(IllegalStateException.class, () -> CryptoAddressGenerator.generateAddress(42L, "ONXC", "Ethereum"));
        } finally {
            if (previousValue == null) {
                System.clearProperty(property);
            } else {
                System.setProperty(property, previousValue);
            }
        }
    }
}
