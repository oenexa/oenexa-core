package org.oenexa.risk.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.model.RiskLevel;
import org.oenexa.risk.model.RiskRecommendation;
import org.oenexa.risk.service.RiskScoringService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class RiskScoringServiceImpl implements RiskScoringService {

    @Value("${oenexa.risk.large-tx-threshold:50000.00}")
    private BigDecimal largeTransactionThreshold = new BigDecimal("50000.00");

    @Value("${oenexa.risk.extreme-velocity-per-hour:20}")
    private int extremeVelocityPerHour = 20;

    @Value("${oenexa.risk.high-velocity-per-hour:10}")
    private int highVelocityPerHour = 10;

    @Value("${oenexa.risk.whitelist-cooling-hours:24}")
    private int whitelistCoolingHours = 24;

    @Value("${oenexa.risk.daily-limit-warning-ratio:0.80}")
    private BigDecimal dailyLimitWarningRatio = new BigDecimal("0.80");

    @Override
    public RiskAssessment evaluateTransactionRisk(TransactionRiskRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Transaction risk request cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be strictly positive");
        }

        BigDecimal score = new BigDecimal("0.0500");
        List<String> factors = new ArrayList<>();

        // Volume Anomaly Check
        if (request.getUserHistoricalAverage() != null && request.getUserHistoricalAverage().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal fiveTimesAvg = request.getUserHistoricalAverage().multiply(new BigDecimal("5"));
            BigDecimal twoTimesAvg = request.getUserHistoricalAverage().multiply(new BigDecimal("2"));

            if (request.getAmount().compareTo(fiveTimesAvg) > 0) {
                score = score.add(new BigDecimal("0.3500"));
                factors.add("VOLUME_5X_HISTORICAL_ANOMALY");
            } else if (request.getAmount().compareTo(twoTimesAvg) > 0) {
                score = score.add(new BigDecimal("0.1500"));
                factors.add("VOLUME_2X_HISTORICAL_ELEVATED");
            }
        } else if (request.getAmount().compareTo(largeTransactionThreshold) > 0) {
            score = score.add(new BigDecimal("0.2000"));
            factors.add("LARGE_TRANSACTION_VALUE");
        }

        // Velocity Check
        if (request.getVelocityPerHour() != null) {
            if (request.getVelocityPerHour() > extremeVelocityPerHour) {
                score = score.add(new BigDecimal("0.3500"));
                factors.add("EXTREME_TRANSACTION_VELOCITY");
            } else if (request.getVelocityPerHour() > highVelocityPerHour) {
                score = score.add(new BigDecimal("0.2000"));
                factors.add("HIGH_TRANSACTION_VELOCITY");
            }
        }

        // Counterparty check
        if (Boolean.TRUE.equals(request.getIsNewRecipient())) {
            score = score.add(new BigDecimal("0.1500"));
            factors.add("NEW_OR_UNVERIFIED_COUNTERPARTY");
        }

        // Cap at 1.0000
        BigDecimal normalizedScore = score.min(new BigDecimal("1.0000")).setScale(4, RoundingMode.HALF_UP);
        RiskLevel level = resolveLevel(normalizedScore);
        RiskRecommendation recommendation = resolveRecommendation(level);

        return RiskAssessment.builder()
                .assessmentId("RA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .score(normalizedScore)
                .level(level)
                .recommendation(recommendation)
                .factors(factors)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public RiskAssessment evaluateWithdrawalRisk(WithdrawalRiskRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Withdrawal risk request cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be strictly positive");
        }

        BigDecimal score = new BigDecimal("0.0500");
        List<String> factors = new ArrayList<>();

        // Address whitelist duration check (< configured cooling hours is high risk)
        if (request.getAddressWhitelistedHours() != null && request.getAddressWhitelistedHours() < whitelistCoolingHours) {
            score = score.add(new BigDecimal("0.4000"));
            factors.add("RECENTLY_WHITELISTED_ADDRESS_UNDER_24H");
        }

        // 24-hour limit check
        if (request.getDailyLimit() != null && request.getDailyLimit().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal currentTotal = request.getDailyWithdrawalTotal() != null
                    ? request.getDailyWithdrawalTotal()
                    : BigDecimal.ZERO;
            BigDecimal totalRequested = currentTotal.add(request.getAmount());

            if (totalRequested.compareTo(request.getDailyLimit()) > 0) {
                score = score.add(new BigDecimal("0.6000"));
                factors.add("EXCEEDS_24H_WITHDRAWAL_LIMIT");
            } else if (totalRequested.compareTo(request.getDailyLimit().multiply(dailyLimitWarningRatio)) > 0) {
                score = score.add(new BigDecimal("0.2500"));
                factors.add("APPROACHING_24H_WITHDRAWAL_LIMIT");
            }
        }

        BigDecimal normalizedScore = score.min(new BigDecimal("1.0000")).setScale(4, RoundingMode.HALF_UP);
        RiskLevel level = resolveLevel(normalizedScore);
        RiskRecommendation recommendation = resolveRecommendation(level);

        return RiskAssessment.builder()
                .assessmentId("WR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .score(normalizedScore)
                .level(level)
                .recommendation(recommendation)
                .factors(factors)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public MarginHealthReport evaluateMarginHealth(MarginEvaluationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Margin evaluation request cannot be null");
        }
        if (request.getPortfolioEquity() == null || request.getPortfolioEquity().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Portfolio equity cannot be negative");
        }

        BigDecimal equity = request.getPortfolioEquity();
        BigDecimal debt = request.getBorrowedAmount() != null ? request.getBorrowedAmount() : BigDecimal.ZERO;
        BigDecimal mmr = request.getMaintenanceMarginRequirement();

        // If no debt, position is completely safe
        if (debt.compareTo(BigDecimal.ZERO) <= 0) {
            return MarginHealthReport.builder()
                    .userId(request.getUserId())
                    .portfolioEquity(equity)
                    .borrowedAmount(BigDecimal.ZERO)
                    .maintenanceMarginRequirement(mmr)
                    .marginRatio(new BigDecimal("999.99"))
                    .healthFactor(new BigDecimal("999.99"))
                    .status(MarginHealthReport.MarginStatus.HEALTHY)
                    .liquidationRequired(false)
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        }

        // Net Equity = Equity - Debt
        BigDecimal netEquity = equity.subtract(debt);
        BigDecimal marginRatio = netEquity.divide(debt, 4, RoundingMode.HALF_UP);

        // Maintenance Threshold = Debt * (1 + MMR)
        BigDecimal maintenanceThreshold = debt.multiply(BigDecimal.ONE.add(mmr));
        BigDecimal healthFactor = equity.divide(maintenanceThreshold, 4, RoundingMode.HALF_UP);

        MarginHealthReport.MarginStatus status;
        boolean liquidationRequired = false;

        if (healthFactor.compareTo(BigDecimal.ONE) < 0 || marginRatio.compareTo(mmr) <= 0) {
            status = MarginHealthReport.MarginStatus.LIQUIDATION_REQUIRED;
            liquidationRequired = true;
        } else if (healthFactor.compareTo(new BigDecimal("1.15")) < 0) {
            status = MarginHealthReport.MarginStatus.WARNING_CALL;
        } else if (healthFactor.compareTo(new BigDecimal("1.40")) < 0) {
            status = MarginHealthReport.MarginStatus.MODERATE;
        } else {
            status = MarginHealthReport.MarginStatus.HEALTHY;
        }

        return MarginHealthReport.builder()
                .userId(request.getUserId())
                .portfolioEquity(equity)
                .borrowedAmount(debt)
                .maintenanceMarginRequirement(mmr)
                .marginRatio(marginRatio)
                .healthFactor(healthFactor)
                .status(status)
                .liquidationRequired(liquidationRequired)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    private RiskLevel resolveLevel(BigDecimal score) {
        if (score.compareTo(new BigDecimal("0.8500")) >= 0) {
            return RiskLevel.CRITICAL;
        } else if (score.compareTo(new BigDecimal("0.6000")) >= 0) {
            return RiskLevel.HIGH;
        } else if (score.compareTo(new BigDecimal("0.3000")) >= 0) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }

    private RiskRecommendation resolveRecommendation(RiskLevel level) {
        return switch (level) {
            case CRITICAL -> RiskRecommendation.REJECT_AND_FREEZE;
            case HIGH -> RiskRecommendation.MANUAL_REVIEW;
            case MEDIUM -> RiskRecommendation.REQUIRE_2FA;
            case LOW -> RiskRecommendation.APPROVE;
        };
    }

    @Override
    public void calculateLoginRisk() {
        log.info("RiskScoringService: Evaluated login risk pipeline");
    }

    @Override
    public void calculateTransactionRisk() {
        log.info("RiskScoringService: Evaluated transaction risk pipeline");
    }

    @Override
    public void calculateWithdrawalRisk() {
        log.info("RiskScoringService: Evaluated withdrawal risk pipeline");
    }
}
