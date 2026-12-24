package org.oenexa.security.pqc;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks what the HTTP client actually negotiates on the wire, including any silent fallback. */
class HybridTlsHandshakeTest {
    private static final String TLS_13 = "TLSv1.3";
    private static final String HYBRID = "X25519MLKEM768";
    private static final String LOOPBACK = "127.0.0.1";
    private static final String TEST_ALIAS = "loopback";
    private static SSLContext serverContext;
    private static TrustManagerFactory trust;

    @BeforeAll
    static void prepareIdentity(@TempDir Path temp) throws Exception {
        Path store = temp.resolve("loopback.p12");
        String envName = "OENEXA_TEST_KEYSTORE_PASSWORD";
        String executable = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
        var tool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-genkeypair", "-noprompt", "-keystore", store.toString(), "-storetype", "PKCS12",
                "-storepass:env", envName, "-alias", TEST_ALIAS, "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "1", "-dname", "CN=loopback", "-ext", "SAN=ip:" + LOOPBACK);
        tool.environment().put(envName, UUID.randomUUID().toString());
        var process = tool.redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Test certificate generation timed out");
            assertEquals(0, process.exitValue(), "JDK keytool failed to create the loopback identity");
        } finally {
            process.destroyForcibly();
        }

        char[] password = tool.environment().remove(envName).toCharArray();
        KeyStore identity = KeyStore.getInstance("PKCS12");
        var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        try (var input = Files.newInputStream(store)) {
            identity.load(input, password);
            keys.init(identity, password);
        } finally {
            Arrays.fill(password, '\0');
        }
        serverContext = SSLContext.getInstance("TLS");
        serverContext.init(keys.getKeyManagers(), null, null);

        KeyStore trusted = KeyStore.getInstance("PKCS12");
        trusted.load(null, null);
        trusted.setCertificateEntry(TEST_ALIAS, identity.getCertificate(TEST_ALIAS));
        trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(trusted);
    }

    private static SSLContext clientTrust() throws Exception {
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, trust.getTrustManagers(), null);
        return context;
    }

    private static HttpsServer serve(String group, AtomicInteger requests) throws IOException {
        HttpsServer server = HttpsServer.create(new InetSocketAddress(LOOPBACK, 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(serverContext) {
            @Override
            public void configure(HttpsParameters parameters) {
                var tls = getSSLContext().getDefaultSSLParameters();
                tls.setProtocols(new String[]{TLS_13});
                tls.setNamedGroups(new String[]{group});
                parameters.setSSLParameters(tls);
            }
        });
        server.createContext("/", exchange -> {
            try (exchange) {
                requests.incrementAndGet();
                exchange.sendResponseHeaders(204, -1);
            }
        });
        server.start();
        return server;
    }

    private static HttpRequest request(HttpsServer server) {
        return HttpRequest.newBuilder(URI.create("https://" + LOOPBACK + ":" + server.getAddress().getPort()))
                .timeout(Duration.ofSeconds(5)).GET().build();
    }

    @Test
    @DisplayName("Given a trusted hybrid-only peer, When the binding client connects, Then TLS 1.3 negotiates X25519MLKEM768")
    void negotiatesHybridTls() throws Exception {
        // Given
        var requests = new AtomicInteger();
        var server = serve(HYBRID, requests);
        try (var client = HybridTlsClient.create(clientTrust())) {
            // When
            var response = client.send(request(server), HttpResponse.BodyHandlers.discarding());

            // Then
            assertEquals(204, response.statusCode());
            assertEquals(TLS_13, response.sslSession().orElseThrow().getProtocol());
            assertEquals(1, requests.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given a trusted X25519-only peer, When the binding client connects, Then no classical fallback reaches HTTP")
    void refusesClassicalFallback() throws Exception {
        // Given
        var requests = new AtomicInteger();
        var server = serve("x25519", requests);
        try (var control = HttpClient.newBuilder().sslContext(clientTrust()).build();
             var client = HybridTlsClient.create(clientTrust())) {
            var call = request(server);
            assertEquals(204, control.send(call, HttpResponse.BodyHandlers.discarding()).statusCode());

            // When
            assertThrows(SSLHandshakeException.class, () -> client.send(call, HttpResponse.BodyHandlers.discarding()));

            // Then
            assertEquals(1, requests.get(), "Only the control request may reach the classical-only peer");
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given an untrusted hybrid-only peer, When the default binding client connects, Then certificate validation rejects the peer")
    void rejectsUntrustedIdentity() throws Exception {
        // Given
        var requests = new AtomicInteger();
        var server = serve(HYBRID, requests);
        try (var client = HybridTlsClient.create()) {
            // When
            assertThrows(SSLHandshakeException.class, () -> client.send(request(server), HttpResponse.BodyHandlers.discarding()));

            // Then
            assertEquals(0, requests.get());
        } finally {
            server.stop(0);
        }
    }
}
