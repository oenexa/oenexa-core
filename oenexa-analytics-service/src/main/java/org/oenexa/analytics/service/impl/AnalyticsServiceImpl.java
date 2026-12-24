package org.oenexa.analytics.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.analytics.dto.*;
import org.oenexa.analytics.entity.PlatformDailyMetricEntity;
import org.oenexa.analytics.entity.RevenueMetricEntity;
import org.oenexa.analytics.entity.TradingVolumeMetricEntity;
import org.oenexa.analytics.repository.PlatformMetricRepository;
import org.oenexa.analytics.repository.RevenueMetricRepository;
import org.oenexa.analytics.repository.TradingVolumeMetricRepository;
import org.oenexa.analytics.service.AnalyticsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final String DEFAULT_REVENUE_CURRENCY = "USDT";

    private final PlatformMetricRepository platformMetricRepository;
    private final TradingVolumeMetricRepository tradingVolumeMetricRepository;
    private final RevenueMetricRepository revenueMetricRepository;

    public AnalyticsServiceImpl() {
        this.platformMetricRepository = null;
        this.tradingVolumeMetricRepository = null;
        this.revenueMetricRepository = null;
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformMetricsResponse getPlatformMetrics() {
        if (platformMetricRepository == null) {
            return PlatformMetricsResponse.builder().build();
        }
        PlatformDailyMetricEntity entity = platformMetricRepository.findTopByOrderByMetricDateDesc()
                .orElseGet(() -> PlatformDailyMetricEntity.builder()
                        .metricDate(LocalDate.now())
                        .activeUsersCount(0L)
                        .newRegistrationsCount(0L)
                        .totalTradesCount(0L)
                        .totalVolumeUsdt(BigDecimal.ZERO)
                        .totalFeeRevenueUsdt(BigDecimal.ZERO)
                        .averageTradeSizeUsdt(BigDecimal.ZERO)
                        .systemUptimePct(new BigDecimal("99.99"))
                        .build());

        return mapToPlatformResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TradingVolumeMetricsResponse> getTradingVolumeMetrics() {
        if (tradingVolumeMetricRepository == null) {
            return Collections.emptyList();
        }
        return tradingVolumeMetricRepository.findAllByOrderByVolume24hDesc().stream()
                .map(this::mapToVolumeResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TradingVolumeMetricsResponse getTradingVolumeBySymbol(String symbol) {
        if (tradingVolumeMetricRepository == null || symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        return tradingVolumeMetricRepository.findBySymbol(symbol)
                .map(this::mapToVolumeResponse)
                .orElseThrow(() -> new IllegalArgumentException("Trading metrics not found for symbol: " + symbol));
    }

    @Override
    @Transactional(readOnly = true)
    public RevenueMetricsResponse getRevenueMetrics(String period) {
        if (revenueMetricRepository == null) {
            return RevenueMetricsResponse.builder().build();
        }
        RevenueMetricEntity entity;
        if (period != null && !period.isBlank()) {
            entity = revenueMetricRepository.findByPeriod(period)
                    .orElseGet(() -> RevenueMetricEntity.builder()
                            .period(period)
                            .tradingFeeRevenue(BigDecimal.ZERO)
                            .withdrawalFeeRevenue(BigDecimal.ZERO)
                            .listingFeeRevenue(BigDecimal.ZERO)
                            .subscriptionRevenue(BigDecimal.ZERO)
                            .totalGrossRevenue(BigDecimal.ZERO)
                            .netProfit(BigDecimal.ZERO)
                            .currency("USDT")
                            .build());
        } else {
            String currentPeriod = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
            entity = revenueMetricRepository.findTopByOrderByPeriodDesc()
                    .orElseGet(() -> RevenueMetricEntity.builder()
                            .period(currentPeriod)
                            .tradingFeeRevenue(BigDecimal.ZERO)
                            .withdrawalFeeRevenue(BigDecimal.ZERO)
                            .listingFeeRevenue(BigDecimal.ZERO)
                            .subscriptionRevenue(BigDecimal.ZERO)
                            .totalGrossRevenue(BigDecimal.ZERO)
                            .netProfit(BigDecimal.ZERO)
                            .currency("USDT")
                            .build());
        }

        return mapToRevenueResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getAnalyticsOverview() {
        PlatformMetricsResponse platform = getPlatformMetrics();
        List<TradingVolumeMetricsResponse> volumes = getTradingVolumeMetrics();
        RevenueMetricsResponse revenue = getRevenueMetrics(null);

        return AnalyticsOverviewResponse.builder()
                .platformSummary(platform)
                .topVolumeSymbols(volumes)
                .revenueSummary(revenue)
                .build();
    }

    @Override
    @Transactional
    public TradingVolumeMetricsResponse ingestTrade(IngestTradeEventRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("IngestTradeEventRequest cannot be null");
        }
        if (request.getSymbol() == null || request.getSymbol().isBlank()) {
            throw new IllegalArgumentException("Symbol cannot be blank");
        }
        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero");
        }
        if (request.getQuantity() == null || request.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }

        BigDecimal tradeQuote = request.getPrice().multiply(request.getQuantity());

        // 1. Update symbol 24h metrics
        TradingVolumeMetricEntity symbolMetric = null;
        if (tradingVolumeMetricRepository != null) {
            symbolMetric = tradingVolumeMetricRepository.findBySymbol(request.getSymbol())
                    .orElseGet(() -> TradingVolumeMetricEntity.builder()
                            .symbol(request.getSymbol())
                            .volume24h(BigDecimal.ZERO)
                            .highPrice24h(request.getPrice())
                            .lowPrice24h(request.getPrice())
                            .lastPrice(request.getPrice())
                            .priceChangePercent24h(BigDecimal.ZERO)
                            .tradesCount24h(0L)
                            .quoteVolume24h(BigDecimal.ZERO)
                            .build());

            symbolMetric.setLastPrice(request.getPrice());
            if (request.getPrice().compareTo(symbolMetric.getHighPrice24h()) > 0) {
                symbolMetric.setHighPrice24h(request.getPrice());
            }
            if (symbolMetric.getLowPrice24h().compareTo(BigDecimal.ZERO) == 0 ||
                    request.getPrice().compareTo(symbolMetric.getLowPrice24h()) < 0) {
                symbolMetric.setLowPrice24h(request.getPrice());
            }

            symbolMetric.setVolume24h(symbolMetric.getVolume24h().add(request.getQuantity()));
            symbolMetric.setQuoteVolume24h(symbolMetric.getQuoteVolume24h().add(tradeQuote));
            symbolMetric.setTradesCount24h(symbolMetric.getTradesCount24h() + 1);

            if (symbolMetric.getLowPrice24h().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal change = symbolMetric.getLastPrice().subtract(symbolMetric.getLowPrice24h())
                        .divide(symbolMetric.getLowPrice24h(), 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));
                symbolMetric.setPriceChangePercent24h(change);
            }

            symbolMetric = tradingVolumeMetricRepository.save(symbolMetric);
        }

        // 2. Aggregate into Daily Platform Metrics
        if (platformMetricRepository != null) {
            LocalDate today = LocalDate.now();
            PlatformDailyMetricEntity daily = platformMetricRepository.findByMetricDate(today)
                    .orElseGet(() -> PlatformDailyMetricEntity.builder()
                            .metricDate(today)
                            .activeUsersCount(100L)
                            .newRegistrationsCount(5L)
                            .totalTradesCount(0L)
                            .totalVolumeUsdt(BigDecimal.ZERO)
                            .totalFeeRevenueUsdt(BigDecimal.ZERO)
                            .averageTradeSizeUsdt(BigDecimal.ZERO)
                            .systemUptimePct(new BigDecimal("99.99"))
                            .build());

            daily.setTotalTradesCount(daily.getTotalTradesCount() + 1);
            daily.setTotalVolumeUsdt(daily.getTotalVolumeUsdt().add(tradeQuote));
            if (request.getFee() != null) {
                daily.setTotalFeeRevenueUsdt(daily.getTotalFeeRevenueUsdt().add(request.getFee()));
            }
            if (daily.getTotalTradesCount() > 0) {
                daily.setAverageTradeSizeUsdt(daily.getTotalVolumeUsdt().divide(
                        BigDecimal.valueOf(daily.getTotalTradesCount()), 4, RoundingMode.HALF_UP));
            }
            platformMetricRepository.save(daily);
        }

        log.info("Ingested trade for symbol {} price {} qty {}", request.getSymbol(), request.getPrice(), request.getQuantity());

        return symbolMetric != null ? mapToVolumeResponse(symbolMetric) : TradingVolumeMetricsResponse.builder().build();
    }

    @Override
    @Transactional
    public RevenueMetricsResponse ingestRevenue(IngestRevenueEventRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("IngestRevenueEventRequest cannot be null");
        }
        if (request.getSource() == null || request.getSource().isBlank()) {
            throw new IllegalArgumentException("Revenue source cannot be blank");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        String period = request.getPeriod();
        if (period == null || period.isBlank()) {
            period = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }

        RevenueMetricEntity revenue = null;
        if (revenueMetricRepository != null) {
            final String finalPeriod = period;
            String currency = normalizeRevenueCurrency(request.getCurrency());
            revenue = revenueMetricRepository.findByPeriod(finalPeriod)
                    .orElseGet(() -> RevenueMetricEntity.builder()
                            .period(finalPeriod)
                            .tradingFeeRevenue(BigDecimal.ZERO)
                            .withdrawalFeeRevenue(BigDecimal.ZERO)
                            .listingFeeRevenue(BigDecimal.ZERO)
                            .subscriptionRevenue(BigDecimal.ZERO)
                            .totalGrossRevenue(BigDecimal.ZERO)
                            .netProfit(BigDecimal.ZERO)
                            .currency(currency)
                            .build());

            if (!normalizeRevenueCurrency(revenue.getCurrency()).equals(currency)) {
                throw new IllegalArgumentException("Revenue currency does not match the existing period");
            }

            String source = request.getSource().toUpperCase();
            if (source.contains("WITHDRAWAL")) {
                revenue.setWithdrawalFeeRevenue(revenue.getWithdrawalFeeRevenue().add(request.getAmount()));
            } else if (source.contains("LISTING")) {
                revenue.setListingFeeRevenue(revenue.getListingFeeRevenue().add(request.getAmount()));
            } else if (source.contains("SUBSCRIPTION")) {
                revenue.setSubscriptionRevenue(revenue.getSubscriptionRevenue().add(request.getAmount()));
            } else {
                revenue.setTradingFeeRevenue(revenue.getTradingFeeRevenue().add(request.getAmount()));
            }

            BigDecimal totalGross = revenue.getTradingFeeRevenue()
                    .add(revenue.getWithdrawalFeeRevenue())
                    .add(revenue.getListingFeeRevenue())
                    .add(revenue.getSubscriptionRevenue());
            revenue.setTotalGrossRevenue(totalGross);
            // 85% net margin
            revenue.setNetProfit(totalGross.multiply(new BigDecimal("0.85")).setScale(4, RoundingMode.HALF_UP));

            revenue = revenueMetricRepository.save(revenue);
        }

        log.info("Ingested revenue from source {} amount {}", request.getSource(), request.getAmount());

        return revenue != null ? mapToRevenueResponse(revenue) : RevenueMetricsResponse.builder().build();
    }

    private static String normalizeRevenueCurrency(String currency) {
        return currency == null || currency.isBlank()
                ? DEFAULT_REVENUE_CURRENCY
                : currency.strip().toUpperCase(Locale.ROOT);
    }

    private PlatformMetricsResponse mapToPlatformResponse(PlatformDailyMetricEntity entity) {
        return PlatformMetricsResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .metricDate(entity.getMetricDate())
                .activeUsersCount(entity.getActiveUsersCount())
                .newRegistrationsCount(entity.getNewRegistrationsCount())
                .totalTradesCount(entity.getTotalTradesCount())
                .totalVolumeUsdt(entity.getTotalVolumeUsdt())
                .totalFeeRevenueUsdt(entity.getTotalFeeRevenueUsdt())
                .averageTradeSizeUsdt(entity.getAverageTradeSizeUsdt())
                .systemUptimePct(entity.getSystemUptimePct())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private TradingVolumeMetricsResponse mapToVolumeResponse(TradingVolumeMetricEntity entity) {
        return TradingVolumeMetricsResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .symbol(entity.getSymbol())
                .volume24h(entity.getVolume24h())
                .highPrice24h(entity.getHighPrice24h())
                .lowPrice24h(entity.getLowPrice24h())
                .lastPrice(entity.getLastPrice())
                .priceChangePercent24h(entity.getPriceChangePercent24h())
                .tradesCount24h(entity.getTradesCount24h())
                .quoteVolume24h(entity.getQuoteVolume24h())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private RevenueMetricsResponse mapToRevenueResponse(RevenueMetricEntity entity) {
        return RevenueMetricsResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .period(entity.getPeriod())
                .tradingFeeRevenue(entity.getTradingFeeRevenue())
                .withdrawalFeeRevenue(entity.getWithdrawalFeeRevenue())
                .listingFeeRevenue(entity.getListingFeeRevenue())
                .subscriptionRevenue(entity.getSubscriptionRevenue())
                .totalGrossRevenue(entity.getTotalGrossRevenue())
                .netProfit(entity.getNetProfit())
                .currency(entity.getCurrency())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
