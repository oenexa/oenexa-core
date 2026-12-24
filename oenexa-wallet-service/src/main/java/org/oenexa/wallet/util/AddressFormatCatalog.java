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

    private static final CatalogData INSTANCE = load(
            System.getProperty(EXTERNAL_PATH_ENV), System.getenv(EXTERNAL_PATH_ENV), CLASSPATH_RESOURCE);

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

    /** External catalogs may extend the bundled native policy, but must preserve every reserved alias. */
    static CatalogData load(String property, String environment, String classpathResource) {
        String externalPath = property == null || property.isBlank() ? environment : property;
        try (InputStream in = AddressFormatCatalog.class.getResourceAsStream(classpathResource)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource: " + classpathResource);
            }
            CatalogData bundled = MAPPER.readValue(in, CatalogData.class);
            if (externalPath == null || externalPath.isBlank()) {
                return bundled;
            }
            try (InputStream external = Files.newInputStream(Path.of(externalPath))) {
                CatalogData configured = MAPPER.readValue(external, CatalogData.class);
                FormatSpec reserved = bundled.formats().get(AddressFormat.PQC_FORMAT_KEY);
                FormatSpec nativePolicy = configured.formats().get(AddressFormat.PQC_FORMAT_KEY);
                if (!nativePolicy.currencyCodes().containsAll(reserved.currencyCodes())
                        || !nativePolicy.chainTokens().containsAll(reserved.chainTokens())) {
                    throw new IllegalStateException("External catalog must preserve the native PQC network policy");
                }
                return configured;
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load address format JSON catalog", e);
        }
    }

    record CatalogData(
            List<String> extraMemoNetworkTokens,
            Map<String, FormatSpec> formats
    ) {
        CatalogData {
            if (formats.get(AddressFormat.DEFAULT_FORMAT_KEY) == null) {
                throw new IllegalStateException("Missing default format in address-formats.json");
            }
            FormatSpec nativePolicy = formats.get(AddressFormat.PQC_FORMAT_KEY);
            if (nativePolicy == null || !nativePolicy.exactMatchOnly()) {
                throw new IllegalStateException("A native PQC format with exact alias matching is required");
            }
        }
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
