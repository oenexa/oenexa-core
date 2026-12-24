package org.oenexa.risk.kafka.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.model.RiskLevel;
import org.oenexa.risk.service.RiskScoringService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
@RequiredArgsConstructor
public class RiskEventConsumer {

    private final RiskScoringService riskScoringService;

    private final AtomicLong processedEventCount = new AtomicLong(0);
    private final AtomicLong highRiskAlertCount = new AtomicLong(0);
    private volatile RiskAssessment lastProcessedAssessment;

    @KafkaListener(topics = "${oenexa.kafka.topics.risk-events:oenexa.risk.events}", groupId = "${spring.kafka.consumer.group-id:oenexa-risk-group}", autoStartup = "${oenexa.kafka.risk.enabled:false}")
    public void onMessage(String payload) {
        log.info("RiskEventConsumer: Received raw risk message payload from Kafka: {}", payload);
        processRawPayload(payload);
    }

    /**
     * Direct processing engine for transaction risk events.
     */
    public RiskAssessment processTransactionEvent(TransactionRiskRequest request) {
        log.info("RiskEventConsumer: Ingesting transaction risk event for user {}", request.getUserId());
        RiskAssessment assessment = riskScoringService.evaluateTransactionRisk(request);
        recordAssessment(assessment);
        return assessment;
    }

    /**
     * Direct processing engine for withdrawal risk events.
     */
    public RiskAssessment processWithdrawalEvent(WithdrawalRiskRequest request) {
        log.info("RiskEventConsumer: Ingesting withdrawal risk event for user {}", request.getUserId());
        RiskAssessment assessment = riskScoringService.evaluateWithdrawalRisk(request);
        recordAssessment(assessment);
        return assessment;
    }

    /**
     * Direct processing engine for margin health evaluations.
     */
    public MarginHealthReport processMarginEvent(MarginEvaluationRequest request) {
        log.info("RiskEventConsumer: Ingesting margin evaluation event for user {}", request.getUserId());
        MarginHealthReport report = riskScoringService.evaluateMarginHealth(request);
        processedEventCount.incrementAndGet();
        if (report.isLiquidationRequired()) {
            highRiskAlertCount.incrementAndGet();
            log.warn("CRITICAL: Liquidation event triggered for user: {}", report.getUserId());
        }
        return report;
    }

    public void processRawPayload(String payload) {
        processedEventCount.incrementAndGet();
        if (payload != null && payload.contains("CRITICAL")) {
            highRiskAlertCount.incrementAndGet();
        }
    }

    private void recordAssessment(RiskAssessment assessment) {
        processedEventCount.incrementAndGet();
        this.lastProcessedAssessment = assessment;
        if (assessment.getLevel() == RiskLevel.HIGH || assessment.getLevel() == RiskLevel.CRITICAL) {
            highRiskAlertCount.incrementAndGet();
            log.warn("RISK ALERT: Elevated risk detected: AssessmentId={}, Level={}, Recommendation={}",
                    assessment.getAssessmentId(), assessment.getLevel(), assessment.getRecommendation());
        }
    }

    public long getProcessedEventCount() {
        return processedEventCount.get();
    }

    public long getHighRiskAlertCount() {
        return highRiskAlertCount.get();
    }

    public RiskAssessment getLastProcessedAssessment() {
        return lastProcessedAssessment;
    }
}
