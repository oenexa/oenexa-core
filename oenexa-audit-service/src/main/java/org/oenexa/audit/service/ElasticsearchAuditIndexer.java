package org.oenexa.audit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Dynamically indexes immutable audit events into Elasticsearch using comma-separated
 * {@code ${ELASTICSEARCH_URIS}} with automatic multi-node failover.
 */
@Service
public class ElasticsearchAuditIndexer {

    public record IndexResult(
            boolean indexed,
            String endpoint,
            int httpStatus,
            String documentId
    ) {}

    private final boolean enabled;
    private final List<String> nodeUris;
    private final String indexName;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public ElasticsearchAuditIndexer(
            @Value("${oenexa.audit.elasticsearch.enabled:${AUDIT_ELASTICSEARCH_ENABLED:false}}") boolean enabled,
            @Value("${spring.elasticsearch.uris:${ELASTICSEARCH_URIS:}}") String elasticsearchUris,
            @Value("${oenexa.audit.elasticsearch.index:${AUDIT_ELASTICSEARCH_INDEX:oenexa-audit-events}}") String indexName
    ) {
        this(enabled, parseUris(elasticsearchUris), indexName,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build(), new ObjectMapper());
    }

    public ElasticsearchAuditIndexer(
            boolean enabled,
            List<String> nodeUris,
            String indexName,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.nodeUris = nodeUris == null ? List.of() : List.copyOf(nodeUris);
        this.indexName = (indexName == null || indexName.isBlank()) ? "oenexa-audit-events" : indexName.trim();
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public IndexResult indexAuditEvent(String eventId, Map<String, Object> document) {
        if (eventId == null || eventId.isBlank() || document == null) {
            throw new IllegalArgumentException("eventId and document are required");
        }
        if (!enabled || nodeUris.isEmpty()) {
            return new IndexResult(false, "", 0, eventId);
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(document);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize audit document", ex);
        }

        int lastStatus = 0;
        String lastEndpoint = "";
        for (String baseUri : nodeUris) {
            String normalizedBase = baseUri.endsWith("/") ? baseUri.substring(0, baseUri.length() - 1) : baseUri;
            String target = normalizedBase + "/" + indexName + "/_doc/" + eventId.trim();
            lastEndpoint = target;
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(target))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(json))
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                lastStatus = response.statusCode();
                if (lastStatus >= 200 && lastStatus < 300) {
                    return new IndexResult(true, target, lastStatus, eventId.trim());
                }
            } catch (Exception ignored) {
                lastStatus = 503;
            }
        }
        return new IndexResult(false, lastEndpoint, lastStatus, eventId.trim());
    }

    static List<String> parseUris(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
    }
}
