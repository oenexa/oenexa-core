package org.oenexa.wallet.util;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads declarative coin/network address format rules dynamically from JSON
 * ({@code classpath:/address-formats.json} or external file via {@code OENEXA_ADDRESS_FORMATS_PATH}).
 *
 * <p>No coin or blockchain names are hardcoded in Java; all formats are parsed from JSON.
 */
final class AddressFormatCatalog {

    private static final String CLASSPATH_RESOURCE = "/address-formats.json";
    private static final String EXTERNAL_PATH_ENV = "OENEXA_ADDRESS_FORMATS_PATH";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final CatalogData INSTANCE = load();

    private AddressFormatCatalog() {
    }

    static CatalogData get() {
        return INSTANCE;
    }

    static Optional<FormatSpec> findSpec(String formatKey) {
        if (formatKey == null || formatKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(INSTANCE.formats().get(formatKey.trim().toUpperCase(Locale.ROOT)));
    }

    private static CatalogData load() {
        String externalPath = System.getProperty(EXTERNAL_PATH_ENV);
        if (externalPath == null || externalPath.isBlank()) {
            externalPath = System.getenv(EXTERNAL_PATH_ENV);
        }
        try {
            if (externalPath != null && !externalPath.isBlank()) {
                try (InputStream in = Files.newInputStream(Path.of(externalPath))) {
                    return MAPPER.readValue(in, CatalogData.class);
                }
            }
            try (InputStream in = AddressFormatCatalog.class.getResourceAsStream(CLASSPATH_RESOURCE)) {
                if (in == null) {
                    throw new IllegalStateException("Missing classpath resource: " + CLASSPATH_RESOURCE);
                }
                return MAPPER.readValue(in, CatalogData.class);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load address format JSON catalog", e);
        }
    }

    record CatalogData(
            List<String> extraMemoNetworkTokens,
            Map<String, FormatSpec> formats
    ) {
    }

    record FormatSpec(
            List<String> chainTokens,
            List<String> currencyCodes,
            boolean exactMatchOnly,
            boolean tagRequired,
            String tagRequiredOnlyWhenChainContains,
            String prefix,
            int bodyLength,
            AddressFormat.Alphabet alphabet,
            int stride,
            List<ValidationRule> validationRules
    ) {
    }

    record ValidationRule(
            List<String> prefixes,
            int minLength,
            int maxLength,
            AddressFormat.Alphabet alphabet,
            boolean stripPrefix
    ) {
    }
}
