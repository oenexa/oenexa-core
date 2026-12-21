package org.oenexa.wallet.util;

import org.oenexa.security.pqc.PqcWalletAddressVerifier;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Single source of truth for supported blockchain address formats, network aliases,
 * memo/tag requirements, and format validation rules.
 *
 * <p>Replaces duplicated coin/network {@code if/else} ladders with an extensible
 * strategy enum so adding or updating a network requires editing only one place.
 */
public enum AddressFormat {

    OENEXA_PQC(
            Set.of("OENEXA", "ONXC", "OENEXA_PQC", "OENEXA_SHIELDED"),
            Set.of("ONXC"),
            false,
            "",
            0,
            Alphabet.HEX,
            0
    ) {
        @Override
        public boolean isValid(String address) {
            return PqcWalletAddressVerifier.isCanonicalAddress(address);
        }
    },

    RIPPLE(
            Set.of("XRP", "RIPPLE"),
            Set.of("XRP"),
            true,
            "r",
            33,
            Alphabet.BASE58,
            17
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("r")
                    && address.length() >= 25
                    && address.length() <= 35
                    && Alphabet.BASE58.matches(address);
        }
    },

    DOGECOIN(
            Set.of("DOGE", "DOGECOIN"),
            Set.of("DOGE"),
            false,
            "D",
            33,
            Alphabet.BASE58,
            19
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("D")
                    && address.length() == 34
                    && Alphabet.BASE58.matches(address);
        }
    },

    CARDANO(
            Set.of("ADA", "CARDANO"),
            Set.of("ADA"),
            false,
            "addr1",
            54,
            Alphabet.BECH32,
            23
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("addr1")
                    && address.length() >= 58
                    && address.length() <= 108
                    && Alphabet.BECH32.matches(address.substring(5));
        }
    },

    POLKADOT(
            Set.of("DOT", "POLKADOT"),
            Set.of("DOT"),
            false,
            "1",
            46,
            Alphabet.BASE58,
            29
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("1")
                    && address.length() >= 47
                    && address.length() <= 48
                    && Alphabet.BASE58.matches(address);
        }
    },

    COSMOS(
            Set.of("ATOM", "COSMOS"),
            Set.of("ATOM"),
            true,
            "cosmos1",
            38,
            Alphabet.BECH32,
            31
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("cosmos1")
                    && address.length() == 45
                    && Alphabet.BECH32.matches(address.substring(7));
        }
    },

    TRON(
            Set.of("TRON", "TRC"),
            Set.of("TRX"),
            true,
            "T",
            33,
            Alphabet.BASE58,
            7
    ) {
        @Override
        public boolean isValid(String address) {
            return address.startsWith("T")
                    && address.length() == 34
                    && Alphabet.BASE58.matches(address);
        }
    },

    BITCOIN(
            Set.of("BTC", "BITCOIN"),
            Set.of("BTC"),
            false,
            "bc1q",
            38,
            Alphabet.BECH32,
            11
    ) {
        @Override
        public boolean isValid(String address) {
            if (address.startsWith("bc1")) {
                return address.length() >= 42
                        && address.length() <= 62
                        && Alphabet.BECH32.matches(address.substring(3));
            }
            if (address.startsWith("1") || address.startsWith("3")) {
                return address.length() >= 26
                        && address.length() <= 35
                        && Alphabet.BASE58.matches(address);
            }
            return false;
        }
    },

    SOLANA(
            Set.of("SOL", "SOLANA"),
            Set.of("SOL"),
            false,
            "",
            44,
            Alphabet.BASE58,
            13
    ) {
        @Override
        public boolean isValid(String address) {
            return address.length() >= 32
                    && address.length() <= 44
                    && Alphabet.BASE58.matches(address);
        }
    },

    /**
     * Default fallback for EVM-compatible networks (Ethereum, ERC-20, BEP-20,
     * Polygon, Arbitrum, Optimism, Avalanche C-Chain, BSC).
     */
    EVM(
            Set.of("ETH", "ETHEREUM", "ERC20", "BEP20", "BSC", "POLYGON", "ARBITRUM", "OPTIMISM", "AVAX", "AVALANCHE"),
            Set.of("ETH"),
            false,
            "0x",
            20,
            Alphabet.HEX,
            1
    ) {
        @Override
        public boolean isValid(String address) {
            if (address.length() != 42 || (!address.startsWith("0x") && !address.startsWith("0X"))) {
                return false;
            }
            return Alphabet.HEX.matches(address.substring(2));
        }

        @Override
        public String encodeFromHash(byte[] hash) {
            char[] hexChars = Alphabet.HEX.chars;
            StringBuilder sb = new StringBuilder(42).append("0x");
            for (int i = 0; i < 20; i++) {
                sb.append(hexChars[(hash[i] >> 4) & 0x0F]);
                sb.append(hexChars[hash[i] & 0x0F]);
            }
            return sb.toString();
        }
    };

    private static final Set<String> EXTRA_MEMO_NETWORK_TOKENS = Set.of("TON", "BEP2", "EOS");
    private static final AtomicReference<RegistryProvider> REGISTRY_PROVIDER = new AtomicReference<>();

    /**
     * Pluggable database-backed lookup provider (wired by {@code AssetNetworkRegistryService}).
     */
    public interface RegistryProvider {
        Optional<AddressFormat> findFormat(String currency, String blockchain);

        Optional<Boolean> findRequiresTag(String blockchain);
    }

    public static void setRegistryProvider(RegistryProvider provider) {
        REGISTRY_PROVIDER.set(provider);
    }

    public static void clearRegistryProvider(RegistryProvider expected) {
        REGISTRY_PROVIDER.compareAndSet(expected, null);
    }

    private final Set<String> chainTokens;
    private final Set<String> currencyCodes;
    private final boolean tagRequired;
    private final String prefix;
    private final int bodyLength;
    private final Alphabet alphabet;
    private final int stride;

    AddressFormat(
            Set<String> chainTokens,
            Set<String> currencyCodes,
            boolean tagRequired,
            String prefix,
            int bodyLength,
            Alphabet alphabet,
            int stride
    ) {
        this.chainTokens = chainTokens;
        this.currencyCodes = currencyCodes;
        this.tagRequired = tagRequired;
        this.prefix = prefix;
        this.bodyLength = bodyLength;
        this.alphabet = alphabet;
        this.stride = stride;
    }

    public abstract boolean isValid(String address);

    public boolean isTagRequired() {
        return tagRequired;
    }

    public String encodeFromHash(byte[] hash) {
        if (this == OENEXA_PQC) {
            throw new IllegalStateException(
                    "ONXC native addresses must be derived from an ML-DSA-65 public key and bound with proof of possession");
        }
        StringBuilder sb = new StringBuilder(prefix.length() + bodyLength).append(prefix);
        String chars = alphabet.value;
        int len = chars.length();
        for (int i = 0; i < bodyLength; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * stride) % len;
            sb.append(chars.charAt(idx));
        }
        return sb.toString();
    }

    /**
     * Resolves the canonical {@link AddressFormat} from the database registry first,
     * falling back to built-in format rules when no DB entry or provider is registered.
     */
    public static AddressFormat resolve(String currency, String blockchain) {
        RegistryProvider provider = REGISTRY_PROVIDER.get();
        if (provider != null) {
            Optional<AddressFormat> fromDb = provider.findFormat(currency, blockchain);
            if (fromDb.isPresent()) {
                return fromDb.get();
            }
        }

        String curr = normalize(currency);
        String chain = normalize(blockchain);

        if (OENEXA_PQC.matchesExact(curr, chain)) {
            return OENEXA_PQC;
        }
        for (AddressFormat format : values()) {
            if (format == OENEXA_PQC || format == EVM) {
                continue;
            }
            if (format.matchesToken(curr, chain)) {
                return format;
            }
        }
        return EVM;
    }

    /**
     * Returns true if the given blockchain requires a numeric destination tag or memo,
     * checking the database registry first before falling back to built-in rules.
     */
    public static boolean requiresAddressTag(String blockchain) {
        RegistryProvider provider = REGISTRY_PROVIDER.get();
        if (provider != null) {
            Optional<Boolean> fromDb = provider.findRequiresTag(blockchain);
            if (fromDb.isPresent()) {
                return fromDb.get();
            }
        }

        String chain = normalize(blockchain);
        if (chain.isEmpty()) {
            return false;
        }
        for (String token : EXTRA_MEMO_NETWORK_TOKENS) {
            if (chain.contains(token)) {
                return true;
            }
        }
        AddressFormat format = resolve(null, chain);
        if (format == TRON) {
            return chain.contains("TRC");
        }
        return format.isTagRequired();
    }

    private boolean matchesExact(String curr, String chain) {
        return currencyCodes.contains(curr) || chainTokens.contains(chain);
    }

    private boolean matchesToken(String curr, String chain) {
        if (!curr.isEmpty() && currencyCodes.contains(curr)) {
            return true;
        }
        if (!chain.isEmpty()) {
            for (String token : chainTokens) {
                if (chain.contains(token)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    enum Alphabet {
        BASE58("123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"),
        BECH32("qpzry9x8gf2tvdw0s3jn54khce6mua7l"),
        HEX("0123456789abcdef");

        final String value;
        final char[] chars;

        Alphabet(String value) {
            this.value = value;
            this.chars = value.toCharArray();
        }

        boolean matches(String input) {
            if (this == HEX) {
                for (int i = 0; i < input.length(); i++) {
                    if (Character.digit(input.charAt(i), 16) == -1) {
                        return false;
                    }
                }
                return true;
            }
            for (int i = 0; i < input.length(); i++) {
                if (value.indexOf(input.charAt(i)) == -1) {
                    return false;
                }
            }
            return true;
        }
    }
}
