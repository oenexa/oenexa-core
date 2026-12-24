package org.oenexa.audit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ElasticsearchAuditIndexer: Dynamic ELASTICSEARCH_URIS Indexing & Failover")
class ElasticsearchAuditIndexerTest {

    @Test
    @DisplayName("Given indexing disabled or empty URIs, when indexing an event, then returns indexed=false without network calls")
    void givenDisabledIndexer_whenIndexing_thenSkipsWithoutNetworkCall() {
        ElasticsearchAuditIndexer indexer = new ElasticsearchAuditIndexer(
                false, List.of("http://127.0.0.1:1"), "oenexa-audit-events",
                HttpClient.newHttpClient(), new ObjectMapper());

        var result = indexer.indexAuditEvent("evt-1", Map.of("action", "LOGIN"));
        assertFalse(result.indexed());
        assertEquals(0, result.httpStatus());
    }

    @Test
    @DisplayName("Given primary Elasticsearch node returning 503 and healthy secondary node, when indexing, then fails over seamlessly and indexes document")
    void givenPrimaryFailsAndSecondaryHealthy_whenIndexing_thenFailsOverAndSucceeds() throws Exception {
        AtomicReference<String> capturedPath = new AtomicReference<>();
        AtomicReference<String> capturedBody = new AtomicReference<>();

        HttpServer primary = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        primary.createContext("/", ex -> {
            ex.sendResponseHeaders(503, -1);
            ex.close();
        });
        primary.start();

        HttpServer secondary = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        secondary.createContext("/", ex -> {
            capturedPath.set(ex.getRequestURI().getPath());
            capturedBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = "{\"result\":\"created\"}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(201, resp.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(resp);
            }
        });
        secondary.start();

        try {
            String uris = "http://127.0.0.1:" + primary.getAddress().getPort()
                    + ", http://127.0.0.1:" + secondary.getAddress().getPort();
            ElasticsearchAuditIndexer indexer = new ElasticsearchAuditIndexer(
                    true, ElasticsearchAuditIndexer.parseUris(uris), "oenexa-audit-events",
                    HttpClient.newHttpClient(), new ObjectMapper());

            var result = indexer.indexAuditEvent("evt-42", Map.of("actor", "admin-1", "action", "WITHDRAWAL_APPROVED"));

            assertTrue(result.indexed());
            assertEquals(201, result.httpStatus());
            assertEquals("/oenexa-audit-events/_doc/evt-42", capturedPath.get());
            assertTrue(capturedBody.get().contains("WITHDRAWAL_APPROVED"));
        } finally {
            primary.stop(0);
            secondary.stop(0);
        }
    }

    @Test
    @DisplayName("Given edge inputs, unreachable nodes, serialization failures, and null integrity fields, then all fallback and error paths behave fail-closed")
    void givenEdgeInputsAndUnreachableNodes_whenInvoked_thenCoversAllBranches() {
        // 3-arg constructor + null/blank parseUris + trailing slash + unreachable node
        ElasticsearchAuditIndexer autowiredIndexer = new ElasticsearchAuditIndexer(true, "http://127.0.0.1:1/", " ");
        var unreachable = autowiredIndexer.indexAuditEvent("evt-down", Map.of("k", "v"));
        assertFalse(unreachable.indexed());
        assertEquals(503, unreachable.httpStatus());

        // Null nodeUris & null indexName
        ElasticsearchAuditIndexer nullListIndexer = new ElasticsearchAuditIndexer(
                true, null, null, HttpClient.newHttpClient(), new ObjectMapper());
        assertFalse(nullListIndexer.indexAuditEvent("evt-empty", Map.of("k", "v")).indexed());

        // Validation guards
        assertThrows(IllegalArgumentException.class, () -> autowiredIndexer.indexAuditEvent(null, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> autowiredIndexer.indexAuditEvent("  ", Map.of()));
        assertThrows(IllegalArgumentException.class, () -> autowiredIndexer.indexAuditEvent("evt", null));

        // Serialization failure
        assertThrows(IllegalStateException.class,
                () -> autowiredIndexer.indexAuditEvent("evt-bad", Map.of("bad", new Object())));

        assertTrue(ElasticsearchAuditIndexer.parseUris(null).isEmpty());
        assertTrue(ElasticsearchAuditIndexer.parseUris("   ").isEmpty());
        assertEquals(List.of("http://a"), ElasticsearchAuditIndexer.parseUris(" , http://a , "));

        // AuditEventIntegrityService safe(null) branch
        AuditEventIntegrityService integrity = new AuditEventIntegrityService();
        String hash = integrity.computeAuditHash(
                AuditEventIntegrityService.GENESIS_AUDIT_HASH,
                new AuditEventIntegrityService.AuditChainEntry(null, null, null, null, null, null)
        );
        assertEquals(64, hash.length());
    }
}
