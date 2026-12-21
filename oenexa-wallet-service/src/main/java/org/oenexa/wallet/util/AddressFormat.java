package org.oenexa.wallet.util;

import org.oenexa.security.pqc.PqcWalletAddressVerifier;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Dynamic, data-driven blockchain address format parsed from JSON ({@code address-formats.json})
 * and overridden by the database registry ({@link RegistryProvider}).
 *
 * <p>Zero coin or blockchain names are hardcoded as enum constants; new coins/networks can be
 * added purely in JSON or the {@code supported_asset_networks} database table.
 */
public final class AddressFormat {

    public static final String PQC_FORMAT_KEY = "OENEXA_PQC";
    public static final String DEFAULT_FORMAT_KEY = "EVM";
    public static final AddressFormat OENEXA_PQC = of(PQC_FORMAT_KEY);

    private static final AtomicReference<RegistryProvider> REGISTRY_PROVIDER = new AtomicReference<>();

    private final String key;
    private final AddressFormatCatalog.FormatSpec spec;

    private AddressFormat(String key, AddressFormatCatalog.FormatSpec spec) {
        this.key = key;
        this.spec = spec;
    }

    /**
     * Pluggable database-backed lookup provider (wired by {@code AssetNetworkRegistryService}).
     */
    public interface RegistryProvider {
        Optional<String> findFormatKey(String currency, String blockchain);

        Optional<Boolean> findRequiresTag(String blockchain);
    }

    public static void setRegistryProvider(RegistryProvider provider) {
        REGISTRY_PROVIDER.set(provider);
    }

    public static void clearRegistryProvider(RegistryProvider expected) {
        REGISTRY_PROVIDER.compareAndSet(expected, null);
    }

    public static AddressFormat of(String formatKey) {
        String normalized = normalize(formatKey);
        AddressFormatCatalog.FormatSpec spec = AddressFormatCatalog.findSpec(normalized)
                .orElseGet(() -> AddressFormatCatalog.findSpec(DEFAULT_FORMAT_KEY)
                        .orElseThrow(() -> new IllegalStateException("Missing default format in address-formats.json")));
        String resolvedKey = AddressFormatCatalog.findSpec(normalized).isPresent() ? normalized : DEFAULT_FORMAT_KEY;
        return new AddressFormat(resolvedKey, spec);
    }

    public String key() {
        return key;
    }

    public boolean isNativePqc() {
        return PQC_FORMAT_KEY.equals(key);
    }

    public boolean isValid(String address) {
        if (isNativePqc()) {
            return PqcWalletAddressVerifier.isCanonicalAddress(address);
        }
        for (AddressFormatCatalog.ValidationRule rule : spec.validationRules()) {
            if (matchesRule(address, rule)) {
                return true;
            }
        }
        return false;
    }

    public boolean isTagRequired() {
        return spec.tagRequired();
    }

    public String encodeFromHash(byte[] hash) {
        if (isNativePqc()) {
            throw new IllegalStateException(
                    "ONXC native addresses must be derived from an ML-DSA-65 public key and bound with proof of possession");
        }
        if (spec.alphabet() == Alphabet.HEX) {
            char[] hexChars = Alphabet.HEX.chars;
            StringBuilder sb = new StringBuilder(spec.prefix().length() + spec.bodyLength() * 2)
                    .append(spec.prefix());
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
     * Resolves the {@link AddressFormat} from the database registry first,
     * falling back to rules parsed dynamically from {@code address-formats.json}.
     */
    public static AddressFormat resolve(String currency, String blockchain) {
        RegistryProvider provider = REGISTRY_PROVIDER.get();
        if (provider != null) {
            Optional<String> fromDb = provider.findFormatKey(currency, blockchain);
            if (fromDb.isPresent()) {
                return of(fromDb.get());
            }
        }

        String curr = normalize(currency);
        String chain = normalize(blockchain);
        Map<String, AddressFormatCatalog.FormatSpec> formats = AddressFormatCatalog.get().formats();

        AddressFormatCatalog.FormatSpec pqcSpec = formats.get(PQC_FORMAT_KEY);
        if (pqcSpec != null && matchesSpec(pqcSpec, curr, chain)) {
            return new AddressFormat(PQC_FORMAT_KEY, pqcSpec);
        }

        for (Map.Entry<String, AddressFormatCatalog.FormatSpec> entry : formats.entrySet()) {
            String formatKey = entry.getKey();
            if (PQC_FORMAT_KEY.equals(formatKey) || DEFAULT_FORMAT_KEY.equals(formatKey)) {
                continue;
            }
            if (matchesSpec(entry.getValue(), curr, chain)) {
                return new AddressFormat(formatKey, entry.getValue());
            }
        }
        return of(DEFAULT_FORMAT_KEY);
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
        if (format.spec.tagRequiredOnlyWhenChainContains() != null
                && !format.spec.tagRequiredOnlyWhenChainContains().isBlank()) {
            return chain.contains(format.spec.tagRequiredOnlyWhenChainContains());
        }
        return format.spec.tagRequired();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AddressFormat that)) return false;
        return Objects.equals(key, that.key);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key);
    }

    @Override
    public String toString() {
        return key;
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
