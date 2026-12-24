package org.oenexa.security.pqc;

import org.springframework.util.function.ThrowingSupplier;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import java.net.http.HttpClient;
import java.security.AlgorithmConstraints;
import java.security.AlgorithmParameters;
import java.security.CryptoPrimitive;
import java.security.Key;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

/** TLS 1.3 client for proof and compliance requests. Never changes process-wide JSSE policy. */
public final class HybridTlsClient {
    private static final String GROUP = "X25519MLKEM768";

    private HybridTlsClient() {}

    public static HttpClient create() {
        return create(ThrowingSupplier.of(SSLContext::getDefault).get());
    }

    static HttpClient create(SSLContext context) {
        var parameters = context.getDefaultSSLParameters();
        parameters.setProtocols(new String[]{"TLSv1.3"});
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        // Java 25 HttpClient copies constraints but can omit SSLParameters.namedGroups.
        // Restrict key agreement on the per-client copy as well as setting the group explicitly.
        parameters.setAlgorithmConstraints(new HybridGroups(parameters));
        parameters.setNamedGroups(new String[]{GROUP});
        return HttpClient.newBuilder().sslContext(context).sslParameters(parameters)
                .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    static final class HybridGroups implements AlgorithmConstraints {
        private final Set<String> disallowed = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        HybridGroups(SSLParameters parameters) {
            disallowed.addAll(Arrays.asList(parameters.getNamedGroups()));
            if (!disallowed.remove(GROUP)) {
                throw new IllegalStateException("JSSE must enable the X25519MLKEM768 group");
            }
        }

        @Override
        public boolean permits(Set<CryptoPrimitive> primitives, String algorithm, AlgorithmParameters parameters) {
            return !primitives.contains(CryptoPrimitive.KEY_AGREEMENT) || !disallowed.contains(algorithm);
        }

        @Override
        public boolean permits(Set<CryptoPrimitive> primitives, Key key) {
            return permits(primitives, key.getAlgorithm(), null);
        }

        @Override
        public boolean permits(Set<CryptoPrimitive> primitives, String algorithm, Key key, AlgorithmParameters parameters) {
            return permits(primitives, algorithm, parameters) && permits(primitives, key);
        }
    }
}
