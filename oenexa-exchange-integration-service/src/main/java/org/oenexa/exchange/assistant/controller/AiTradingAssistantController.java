package org.oenexa.exchange.assistant.controller;

import org.oenexa.exchange.assistant.dto.AssistantAnalysisRequest;
import org.oenexa.exchange.assistant.dto.TradeRecommendationDto;
import org.oenexa.exchange.assistant.service.AiTradingAssistantService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * REST API for Phase 4 AI Trading Assistant recommendations and risk-adjusted sizing.
 */
@RestController
@RequestMapping("/api/v1/ai-assistant")
public class AiTradingAssistantController {

    private final AiTradingAssistantService assistantService;

    public AiTradingAssistantController(AiTradingAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/analyze")
    public ResponseEntity<Map<String, Object>> analyze(@RequestBody AssistantAnalysisRequest request) {
        try {
            TradeRecommendationDto recommendation = assistantService.analyzeMarket(request);
            return ResponseEntity.ok(Map.of("success", true, "data", recommendation));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
