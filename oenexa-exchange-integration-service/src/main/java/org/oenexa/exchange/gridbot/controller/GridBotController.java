package org.oenexa.exchange.gridbot.controller;

import org.oenexa.exchange.gridbot.dto.CreateGridBotRequest;
import org.oenexa.exchange.gridbot.dto.GridBotSnapshot;
import org.oenexa.exchange.gridbot.engine.GridBotEngineService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API for managing 24/7 self-hosted Bitget Spot Grid Trading Bots,
 * pending-order reconciliation, circuit-breaker metrics, and fail-closed kill switch.
 */
@RestController
@RequestMapping("/api/v1/bots")
public class GridBotController {

    private final GridBotEngineService botEngine;

    public GridBotController(GridBotEngineService botEngine) {
        this.botEngine = botEngine;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(Map.of("success", true, "data", botEngine.getStatus()));
    }

    @GetMapping("/circuit-breaker")
    public ResponseEntity<Map<String, Object>> getCircuitBreaker() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", botEngine.getCircuitBreakerMetrics(),
                "auditLog", botEngine.getAuditLog()
        ));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listBots() {
        List<GridBotSnapshot> bots = botEngine.listBots();
        return ResponseEntity.ok(Map.of("success", true, "data", bots, "total", bots.size()));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createBot(@RequestBody CreateGridBotRequest request) {
        try {
            GridBotSnapshot created = botEngine.createBot(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "code", "VALIDATION_ERROR", "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "code", "BOT_STATE_BLOCKED", "message", e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getBot(@PathVariable String id) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.getBot(id)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<Map<String, Object>> startBot(@PathVariable String id) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.startBot(id)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "code", "BOT_STATE_BLOCKED", "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/pause")
    public ResponseEntity<Map<String, Object>> pauseBot(@PathVariable String id) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.pauseBot(id)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/stop")
    public ResponseEntity<Map<String, Object>> stopBot(@PathVariable String id) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.stopBot(id)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/reconcile")
    public ResponseEntity<Map<String, Object>> reconcileBot(@PathVariable String id) {
        try {
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.reconcileBot(id)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/tick")
    public ResponseEntity<Map<String, Object>> tickBot(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        try {
            BigDecimal simulatedPrice = null;
            if (body != null && body.get("simulatedPrice") != null) {
                simulatedPrice = new BigDecimal(String.valueOf(body.get("simulatedPrice")));
            }
            return ResponseEntity.ok(Map.of("success", true, "data", botEngine.evaluateTick(id, simulatedPrice)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "code", "VALIDATION_ERROR", "message", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteBot(@PathVariable String id) {
        try {
            botEngine.deleteBot(id);
            return ResponseEntity.ok(Map.of("success", true, "deleted", id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "code", "NOT_FOUND", "message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "code", "BOT_RUNNING", "message", e.getMessage()));
        }
    }

    @PostMapping("/kill-switch")
    public ResponseEntity<Map<String, Object>> killSwitch(@RequestBody(required = false) Map<String, Object> body) {
        boolean active = body == null || !Boolean.FALSE.equals(body.get("active"));
        String actor = body != null && body.get("actor") != null ? String.valueOf(body.get("actor")) : null;
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        return ResponseEntity.ok(Map.of("success", true, "data", botEngine.setKillSwitch(active, actor, reason)));
    }
}
