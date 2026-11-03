package org.oenexa.risk.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.RiskMetricsResponse;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.kafka.consumer.RiskEventConsumer;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.service.RiskScoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/risk")
@RequiredArgsConstructor
public class RiskController {

    private final RiskScoringService riskScoringService;
    private final RiskEventConsumer riskEventConsumer;

    @PostMapping("/transaction")
    public ResponseEntity<ApiResponse<RiskAssessment>> evaluateTransaction(
            @Valid @RequestBody TransactionRiskRequest request
    ) {
        RiskAssessment assessment = riskEventConsumer.processTransactionEvent(request);
        return ResponseEntity.ok(ApiResponse.success("Transaction risk evaluated", assessment));
    }

    @PostMapping("/withdrawal")
    public ResponseEntity<ApiResponse<RiskAssessment>> evaluateWithdrawal(
            @Valid @RequestBody WithdrawalRiskRequest request
    ) {
        RiskAssessment assessment = riskEventConsumer.processWithdrawalEvent(request);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal risk evaluated", assessment));
    }

    @PostMapping("/margin-health")
    public ResponseEntity<ApiResponse<MarginHealthReport>> evaluateMargin(
            @Valid @RequestBody MarginEvaluationRequest request
    ) {
        MarginHealthReport report = riskEventConsumer.processMarginEvent(request);
        return ResponseEntity.ok(ApiResponse.success("Margin health evaluated", report));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<RiskMetricsResponse>> getMetrics() {
        RiskAssessment last = riskEventConsumer.getLastProcessedAssessment();
        RiskMetricsResponse metrics = RiskMetricsResponse.builder()
                .engineStatus("ONLINE_ACTIVE")
                .totalEventsProcessed(riskEventConsumer.getProcessedEventCount())
                .highRiskAlertsTriggered(riskEventConsumer.getHighRiskAlertCount())
                .lastAssessmentId(last != null ? last.getAssessmentId() : "NONE")
                .build();

        return ResponseEntity.ok(ApiResponse.success("Risk engine metrics retrieved", metrics));
    }
}
