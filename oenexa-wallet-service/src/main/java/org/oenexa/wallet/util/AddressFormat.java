package org.oenexa.wallet.util;

import org.oenexa.security.pqc.PqcWalletAddressVerifier;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Type-safe blockchain address format identifier backed by:
 * <ol>
 *   <li>Database registry ({@link RegistryProvider}, wired by {@code AssetNetworkRegistryService})</li>
 *   <li>Externalizable JSON catalog ({@code address-formats.json} / {@code OENEXA_ADDRESS_FORMATS_PATH})</li>
 * </ol>
 *
 * <p>All network aliases, prefixes, length bounds, and memo/tag rules live in DB/JSON data
 * rather than hardcoded Java {@code if/else} chains.
 */
public enum AddressFormat {

    OENEXA_PQC,
    RIPPLE,
    DOGECOIN,
    CARDANO,
    POLKADOT,
    COSMOS,
    TRON,
    BITCOIN,
    SOLANA,
    EVM;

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

    public boolean isValid(String address) {
        if (this == OENEXA_PQC) {
            return PqcWalletAddressVerifier.isCanonicalAddress(address);
        }
        AddressFormatCatalog.FormatSpec spec = AddressFormatCatalog.specFor(this);
        for (AddressFormatCatalog.ValidationRule rule : spec.validationRules()) {
            if (matchesRule(address, rule)) {
                return true;
            }
        }
        return false;
    }

    public boolean isTagRequired() {
        return AddressFormatCatalog.specFor(this).tagRequired();
    }

    public String encodeFromHash(byte[] hash) {
        if (this == OENEXA_PQC) {
            throw new IllegalStateException(
                    "ONXC native addresses must be derived from an ML-DSA-65 public key and bound with proof of possession");
        }
        AddressFormatCatalog.FormatSpec spec = AddressFormatCatalog.specFor(this);
        if (this == EVM) {
            char[] hexChars = Alphabet.HEX.chars;
            StringBuilder sb = new StringBuilder(42).append(spec.prefix());
            for (int i = 0; i < spec.bodyLength(); i++) {
                sb.append(hexChars[(hash[i] >> 4) & 0x0F]);
                sb.append(hexChars[hash[i] & 0x0F]);
            }
            return sb.toString();
        }
        StringBuilder sb = new StringBuilder(spec.prefix().length() + spec.bodyLength()).append(spec.prefix());
        String chars = spec.alphabet().value;
        int len = chars.length();
        for (int i = 0; i < spec.bodyLength(); i++) {
            int idx = Math.abs(hash[i % hash.length] + i * spec.stride()) % len;
            sb.append(chars.charAt(idx));
        }
        return sb.toString();
    }

    /**
     * Resolves the canonical {@link AddressFormat} from the database registry first,
     * falling back to {@code address-formats.json} when no DB entry or provider is registered.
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

        if (matchesSpec(AddressFormatCatalog.specFor(OENEXA_PQC), curr, chain)) {
            return OENEXA_PQC;
        }
        for (AddressFormat format : values()) {
            if (format == OENEXA_PQC || format == EVM) {
                continue;
            }
            if (matchesSpec(AddressFormatCatalog.specFor(format), curr, chain)) {
                return format;
            }
        }
        return EVM;
    }

    /**
     * Returns true if the given blockchain requires a numeric destination tag or memo,
     * checking the database registry first before falling back to {@code address-formats.json}.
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
        for (String token : AddressFormatCatalog.get().extraMemoNetworkTokens()) {
            if (chain.contains(token)) {
                return true;
            }
        }
        AddressFormat format = resolve(null, chain);
        AddressFormatCatalog.FormatSpec spec = AddressFormatCatalog.specFor(format);
        if (spec.tagRequiredOnlyWhenChainContains() != null && !spec.tagRequiredOnlyWhenChainContains().isBlank()) {
            return chain.contains(spec.tagRequiredOnlyWhenChainContains());
        }
        return spec.tagRequired();
    }

    private static boolean matchesSpec(AddressFormatCatalog.FormatSpec spec, String curr, String chain) {
        if (spec.exactMatchOnly()) {
            return spec.currencyCodes().contains(curr) || spec.chainTokens().contains(chain);
        }
        if (!curr.isEmpty() && spec.currencyCodes().contains(curr)) {
            return true;
        }
        if (!chain.isEmpty()) {
            for (String token : spec.chainTokens()) {
                if (chain.contains(token)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesRule(String address, AddressFormatCatalog.ValidationRule rule) {
        if (address.length() < rule.minLength() || address.length() > rule.maxLength()) {
            return false;
        }
        String payload = address;
        if (rule.prefixes() != null && !rule.prefixes().isEmpty()) {
            String matchedPrefix = null;
            for (String p : rule.prefixes()) {
                if (address.startsWith(p)) {
                    matchedPrefix = p;
                    break;
                }
            }
            if (matchedPrefix == null) {
                return false;
            }
            if (rule.stripPrefix()) {
                payload = address.substring(matchedPrefix.length());
            }
        }
        return rule.alphabet().matches(payload);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    public enum Alphabet {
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
