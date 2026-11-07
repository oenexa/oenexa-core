package org.oenexa.portfolio.controller;

import jakarta.validation.Valid;
import org.oenexa.portfolio.dto.*;
import org.oenexa.portfolio.service.PortfolioService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/portfolio")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping("/summary/{userId}")
    public ResponseEntity<PortfolioSummaryDto> getSummary(@PathVariable String userId) {
        return ResponseEntity.ok(portfolioService.getPortfolioSummary(userId));
    }

    @GetMapping("/positions/{userId}")
    public ResponseEntity<List<PositionDto>> getPositions(@PathVariable String userId) {
        return ResponseEntity.ok(portfolioService.getPositions(userId));
    }

    @GetMapping("/positions/{userId}/{symbol}")
    public ResponseEntity<PositionDto> getPosition(
            @PathVariable String userId,
            @PathVariable String symbol) {
        return ResponseEntity.ok(portfolioService.getPosition(userId, symbol));
    }

    @PostMapping("/trades/record")
    public ResponseEntity<PositionDto> recordTrade(@Valid @RequestBody RecordTradeLotRequest request) {
        return ResponseEntity.ok(portfolioService.recordTrade(request));
    }

    @GetMapping("/performance/{userId}")
    public ResponseEntity<PortfolioPerformanceDto> getPerformance(@PathVariable String userId) {
        return ResponseEntity.ok(portfolioService.getPortfolioPerformance(userId));
    }
}
