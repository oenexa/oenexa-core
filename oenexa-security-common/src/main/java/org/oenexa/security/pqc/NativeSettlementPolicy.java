package org.oenexa.security.pqc;

import java.util.Locale;
import java.util.Set;

/** Reserved ONXC identifiers, independent of fee, routing and confirmation settings. */
public final class NativeSettlementPolicy {
    private static final Set<String> NETWORKS = Set.of("ONXC", "OENEXA", "OENEXA_PQC", "OENEXA_SHIELDED");

    private NativeSettlementPolicy() {}

    /** A match blocks settlement. Non-matches still require normal authorization and validation. */
    public static boolean isHeld(String asset, String network) {
        return (asset != null && "ONXC".equalsIgnoreCase(asset.trim())) || isNativeNetwork(network);
    }

    public static boolean isNativeNetwork(String network) {
        return network != null && NETWORKS.contains(network.trim().toUpperCase(Locale.ROOT));
    }
}
