package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLContext;
import java.security.CryptoPrimitive;
import java.util.Set;
import java.net.http.HttpClient;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class HybridTlsClientTest {
    @Test
    @DisplayName("Given the wallet's outbound clients, When configured, Then only authenticated TLS 1.3 hybrid sessions are allowed")
    void restrictsRemoteConnections() throws Exception {
        // Given
        var trusted = SSLContext.getDefault();

        // When
        try (var client = HybridTlsClient.create()) {
            // Then
            assertArrayEquals(new String[]{"TLSv1.3"}, client.sslParameters().getProtocols());
            var groups = client.sslParameters().getAlgorithmConstraints();
            var agreement = Set.of(CryptoPrimitive.KEY_AGREEMENT);
            assertTrue(groups.permits(agreement, "X25519MLKEM768", null));
            assertFalse(groups.permits(agreement, "x25519", null));
            assertFalse(groups.permits(agreement, "secp256r1", null));
            var xdhKey = java.security.KeyPairGenerator.getInstance("X25519").generateKeyPair().getPublic();
            assertFalse(groups.permits(agreement, "x25519", xdhKey, null));
            assertTrue(groups.permits(agreement, "X25519MLKEM768", xdhKey, null));
            assertTrue(groups.permits(Set.of(CryptoPrimitive.SIGNATURE), "secp256r1", null));
            assertEquals(HttpClient.Redirect.NEVER, client.followRedirects());
            assertSame(trusted, client.sslContext());
            assertEquals(Duration.ofSeconds(3), client.connectTimeout().orElseThrow());
        }
    }

    @Test
    @DisplayName("Given a disallowed key algorithm, When the protocol label is allowed, Then the key constraint still applies")
    void checksActualKeyAsWellAsProtocolLabel() throws Exception {
        // Given
        var key = java.security.KeyPairGenerator.getInstance("X25519").generateKeyPair().getPublic();
        var parameters = new javax.net.ssl.SSLParameters();
        parameters.setNamedGroups(new String[]{"X25519MLKEM768", key.getAlgorithm()});
        var groups = new HybridTlsClient.HybridGroups(parameters);

        // When
        boolean accepted = groups.permits(Set.of(CryptoPrimitive.KEY_AGREEMENT), "X25519MLKEM768", key, null);

        // Then
        assertFalse(accepted);
    }

    @Test
    @DisplayName("Given TLS settings without a hybrid group, When the binding client initializes, Then it rejects the configuration")
    void requiresHybridGroup() {
        // Given
        var classicalOnly = new javax.net.ssl.SSLParameters();
        classicalOnly.setNamedGroups(new String[]{"x25519"});

        // When
        var error = assertThrows(IllegalStateException.class, () -> new HybridTlsClient.HybridGroups(classicalOnly));

        // Then
        assertTrue(error.getMessage().contains("X25519MLKEM768"));
    }
}
