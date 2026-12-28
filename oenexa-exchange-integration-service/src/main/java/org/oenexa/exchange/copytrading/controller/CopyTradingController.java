package org.oenexa.exchange.copytrading.controller;

import org.oenexa.exchange.copytrading.dto.CopySubscription;
import org.oenexa.exchange.copytrading.dto.LeadTradeSignalRequest;
import org.oenexa.exchange.copytrading.dto.LeadTraderProfile;
import org.oenexa.exchange.copytrading.dto.RegisterLeadTraderRequest;
import org.oenexa.exchange.copytrading.dto.ReplicatedOrderResult;
import org.oenexa.exchange.copytrading.dto.SubscribeFollowerRequest;
import org.oenexa.exchange.copytrading.service.CopyTradingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for Phase 4 Copy Trading management and signal replication.
 */
@RestController
@RequestMapping("/api/v1/copy-trading")
public class CopyTradingController {

    private final CopyTradingService copyTradingService;

    public CopyTradingController(CopyTradingService copyTradingService) {
        this.copyTradingService = copyTradingService;
    }

    @PostMapping("/leaders")
    public ResponseEntity<Map<String, Object>> registerLeader(@RequestBody RegisterLeadTraderRequest request) {
        try {
            LeadTraderProfile profile = copyTradingService.registerLeadTrader(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", profile));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/leaders")
    public ResponseEntity<Map<String, Object>> listLeaders() {
        List<LeadTraderProfile> leaders = copyTradingService.listLeadTraders();
        return ResponseEntity.ok(Map.of("success", true, "data", leaders, "total", leaders.size()));
    }

    @PostMapping("/subscriptions")
    public ResponseEntity<Map<String, Object>> subscribe(@RequestBody SubscribeFollowerRequest request) {
        try {
            CopySubscription sub = copyTradingService.subscribe(request);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "data", sub));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/subscriptions")
    public ResponseEntity<Map<String, Object>> listSubscriptions(
            @RequestParam(required = false) String followerUserId
    ) {
        List<CopySubscription> subs = copyTradingService.listSubscriptions(followerUserId);
        return ResponseEntity.ok(Map.of("success", true, "data", subs, "total", subs.size()));
    }

    @DeleteMapping("/subscriptions/{subscriptionId}")
    public ResponseEntity<Map<String, Object>> unsubscribe(@PathVariable String subscriptionId) {
        try {
            CopySubscription updated = copyTradingService.unsubscribe(subscriptionId);
            return ResponseEntity.ok(Map.of("success", true, "data", updated));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/replicate")
    public ResponseEntity<Map<String, Object>> replicateTrade(@RequestBody LeadTradeSignalRequest signal) {
        try {
            List<ReplicatedOrderResult> results = copyTradingService.replicateLeadTrade(signal);
            return ResponseEntity.ok(Map.of("success", true, "data", results, "replicatedCount", results.size()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
