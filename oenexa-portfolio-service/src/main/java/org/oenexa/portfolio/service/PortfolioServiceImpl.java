package org.oenexa.portfolio.service;

import org.oenexa.portfolio.dto.*;
import org.oenexa.portfolio.entity.PortfolioLotEntity;
import org.oenexa.portfolio.entity.PortfolioPositionEntity;
import org.oenexa.portfolio.kafka.PortfolioEventPublisher;
import org.oenexa.portfolio.repository.PortfolioLotRepository;
import org.oenexa.portfolio.repository.PortfolioPositionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class PortfolioServiceImpl implements PortfolioService {

    private static final Logger log = LoggerFactory.getLogger(PortfolioServiceImpl.class);

    private final PortfolioPositionRepository positionRepository;
    private final PortfolioLotRepository lotRepository;
    private final PortfolioEventPublisher eventPublisher;

    private final Map<String, BigDecimal> marketPrices = new ConcurrentHashMap<>();

    public PortfolioServiceImpl(
            PortfolioPositionRepository positionRepository,
            PortfolioLotRepository lotRepository,
            PortfolioEventPublisher eventPublisher) {
        this.positionRepository = positionRepository;
        this.lotRepository = lotRepository;
        this.eventPublisher = eventPublisher;
        initDefaultMarketPrices();
    }

    private void initDefaultMarketPrices() {
        marketPrices.put("BTC", new BigDecimal("68500.00"));
        marketPrices.put("ETH", new BigDecimal("3550.00"));
        marketPrices.put("USDT", new BigDecimal("1.00"));
        marketPrices.put("USDC", new BigDecimal("1.00"));
        marketPrices.put("BNB", new BigDecimal("590.00"));
        marketPrices.put("SOL", new BigDecimal("180.00"));
        marketPrices.put("TRX", new BigDecimal("0.16"));
        marketPrices.put("XRP", new BigDecimal("0.58"));
        marketPrices.put("MATIC", new BigDecimal("0.42"));
        marketPrices.put("DOGE", new BigDecimal("0.15"));
        marketPrices.put("ADA", new BigDecimal("0.40"));
        marketPrices.put("AVAX", new BigDecimal("28.50"));
        marketPrices.put("DOT", new BigDecimal("4.80"));
        marketPrices.put("LINK", new BigDecimal("14.50"));
        marketPrices.put("ATOM", new BigDecimal("5.20"));
    }

    public void updateMarketPrice(String symbol, BigDecimal price) {
        marketPrices.put(normalizeSymbol(symbol), price);
    }

    private String normalizeSymbol(String raw) {
        if (raw == null) return "USDT";
        String s = raw.toUpperCase().trim();
        if (s.contains("-")) {
            return s.split("-")[0];
        }
        if (s.contains("/")) {
            return s.split("/")[0];
        }
        return s;
    }

    private BigDecimal getMarketPrice(String symbol) {
        return marketPrices.getOrDefault(normalizeSymbol(symbol), new BigDecimal("1.00"));
    }

    @Override
    @Transactional
    public PositionDto recordTrade(RecordTradeLotRequest request) {
        String symbol = normalizeSymbol(request.symbol());
        String side = request.side().toUpperCase().trim();
        BigDecimal qty = request.quantity().setScale(8, RoundingMode.HALF_UP);
        BigDecimal priceUsd = request.priceUsd().setScale(8, RoundingMode.HALF_UP);

        PortfolioPositionEntity pos = positionRepository.findByUserIdAndSymbol(request.userId(), symbol)
            .orElseGet(() -> {
                PortfolioPositionEntity p = new PortfolioPositionEntity();
                p.setId(UUID.randomUUID().toString());
                p.setUserId(request.userId());
                p.setSymbol(symbol);
                p.setTotalQuantity(BigDecimal.ZERO);
                p.setAverageEntryPriceUsd(BigDecimal.ZERO);
                p.setTotalCostBasisUsd(BigDecimal.ZERO);
                p.setRealizedPnlUsd(BigDecimal.ZERO);
                return p;
            });

        if ("BUY".equals(side)) {
            // 1. Create a new FIFO lot
            PortfolioLotEntity lot = new PortfolioLotEntity(request.userId(), symbol, priceUsd, qty);
            lotRepository.save(lot);

            // 2. Update Position
            BigDecimal newQty = pos.getTotalQuantity().add(qty).setScale(8, RoundingMode.HALF_UP);
            BigDecimal newCost = pos.getTotalCostBasisUsd().add(qty.multiply(priceUsd)).setScale(8, RoundingMode.HALF_UP);
            BigDecimal avgPrice = newQty.compareTo(BigDecimal.ZERO) > 0 
                ? newCost.divide(newQty, 8, RoundingMode.HALF_UP) 
                : BigDecimal.ZERO.setScale(8, RoundingMode.HALF_UP);

            pos.setTotalQuantity(newQty);
            pos.setTotalCostBasisUsd(newCost);
            pos.setAverageEntryPriceUsd(avgPrice);
            pos.setUpdatedAt(Instant.now());
            positionRepository.save(pos);

        } else if ("SELL".equals(side)) {
            // FIFO Lot depletion
            List<PortfolioLotEntity> openLots = lotRepository.findOpenLotsFifo(request.userId(), symbol);
            BigDecimal remainingToSell = qty;
            BigDecimal realizedPnlThisTrade = BigDecimal.ZERO;

            for (PortfolioLotEntity lot : openLots) {
                if (remainingToSell.compareTo(BigDecimal.ZERO) <= 0) {
                    break;
                }
                BigDecimal take = remainingToSell.min(lot.getRemainingQuantity());
                BigDecimal lotPnl = priceUsd.subtract(lot.getPurchasePriceUsd()).multiply(take);
                realizedPnlThisTrade = realizedPnlThisTrade.add(lotPnl);

                lot.setRemainingQuantity(lot.getRemainingQuantity().subtract(take).setScale(8, RoundingMode.HALF_UP));
                remainingToSell = remainingToSell.subtract(take);
                lotRepository.save(lot);
            }

            BigDecimal newQty = pos.getTotalQuantity().subtract(qty);
            if (newQty.compareTo(BigDecimal.ZERO) < 0) {
                newQty = BigDecimal.ZERO;
            }
            newQty = newQty.setScale(8, RoundingMode.HALF_UP);

            pos.setTotalQuantity(newQty);
            pos.setRealizedPnlUsd(pos.getRealizedPnlUsd().add(realizedPnlThisTrade).setScale(8, RoundingMode.HALF_UP));

            // Recalculate remaining cost basis from remaining open lots
            List<PortfolioLotEntity> remainingLots = lotRepository.findOpenLotsFifo(request.userId(), symbol);
            BigDecimal recalculatedCost = remainingLots.stream()
                .map(l -> l.getRemainingQuantity().multiply(l.getPurchasePriceUsd()))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(8, RoundingMode.HALF_UP);

            pos.setTotalCostBasisUsd(recalculatedCost);
            pos.setAverageEntryPriceUsd(newQty.compareTo(BigDecimal.ZERO) > 0 
                ? recalculatedCost.divide(newQty, 8, RoundingMode.HALF_UP) 
                : BigDecimal.ZERO.setScale(8, RoundingMode.HALF_UP));
            pos.setUpdatedAt(Instant.now());
            positionRepository.save(pos);
        }

        PositionDto result = toPositionDto(pos);
        eventPublisher.publishPositionChanged(request.userId(), result);
        log.info("Recorded {} trade for user {} on {}: qty={}, price={}, newTotalQty={}", 
            side, request.userId(), symbol, qty, priceUsd, pos.getTotalQuantity());
        return result;
    }

    @Override
    public List<PositionDto> getPositions(String userId) {
        return positionRepository.findByUserId(userId).stream()
            .map(this::toPositionDto)
            .collect(Collectors.toList());
    }

    @Override
    public PositionDto getPosition(String userId, String symbol) {
        String sym = normalizeSymbol(symbol);
        return positionRepository.findByUserIdAndSymbol(userId, sym)
            .map(this::toPositionDto)
            .orElseGet(() -> new PositionDto(
                sym,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                getMarketPrice(sym),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO
            ));
    }

    @Override
    public PortfolioSummaryDto getPortfolioSummary(String userId) {
        List<PositionDto> positions = getPositions(userId);

        BigDecimal totalValuation = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        BigDecimal totalUnrealized = BigDecimal.ZERO;
        BigDecimal totalRealized = BigDecimal.ZERO;

        for (PositionDto pos : positions) {
            totalValuation = totalValuation.add(pos.currentValuationUsd());
            totalCost = totalCost.add(pos.totalCostBasisUsd());
            totalUnrealized = totalUnrealized.add(pos.unrealizedPnlUsd());
            totalRealized = totalRealized.add(pos.realizedPnlUsd());
        }

        BigDecimal totalUnrealizedPercent = totalCost.compareTo(BigDecimal.ZERO) > 0
            ? totalUnrealized.divide(totalCost, 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100"))
            : BigDecimal.ZERO;

        List<AssetAllocationDto> allocations = new ArrayList<>();
        if (totalValuation.compareTo(BigDecimal.ZERO) > 0) {
            for (PositionDto pos : positions) {
                if (pos.currentValuationUsd().compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal pct = pos.currentValuationUsd()
                        .divide(totalValuation, 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));
                    allocations.add(new AssetAllocationDto(pos.symbol(), pos.currentValuationUsd(), pct));
                }
            }
        }

        PortfolioSummaryDto summary = new PortfolioSummaryDto(
            userId,
            totalValuation.setScale(2, RoundingMode.HALF_UP),
            totalCost.setScale(2, RoundingMode.HALF_UP),
            totalUnrealized.setScale(2, RoundingMode.HALF_UP),
            totalUnrealizedPercent.setScale(2, RoundingMode.HALF_UP),
            totalRealized.setScale(2, RoundingMode.HALF_UP),
            allocations,
            positions
        );

        eventPublisher.publishPortfolioUpdated(summary);
        return summary;
    }

    @Override
    public PortfolioPerformanceDto getPortfolioPerformance(String userId) {
        PortfolioSummaryDto summary = getPortfolioSummary(userId);
        BigDecimal totalPnl = summary.totalRealizedPnlUsd().add(summary.totalUnrealizedPnlUsd());

        List<PositionDto> active = summary.positions().stream()
            .filter(p -> p.totalQuantity().compareTo(BigDecimal.ZERO) > 0 || p.realizedPnlUsd().compareTo(BigDecimal.ZERO) != 0)
            .toList();

        long profitable = active.stream()
            .filter(p -> p.unrealizedPnlUsd().add(p.realizedPnlUsd()).compareTo(BigDecimal.ZERO) > 0)
            .count();

        BigDecimal winRate = active.isEmpty() 
            ? BigDecimal.ZERO 
            : new BigDecimal(profitable).divide(new BigDecimal(active.size()), 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100"));

        PositionDto best = active.stream()
            .max(Comparator.comparing(PositionDto::unrealizedPnlPercent))
            .orElse(null);

        String bestAsset = best != null ? best.symbol() : "NONE";
        BigDecimal bestReturn = best != null ? best.unrealizedPnlPercent() : BigDecimal.ZERO;

        return new PortfolioPerformanceDto(
            userId,
            totalPnl.setScale(2, RoundingMode.HALF_UP),
            winRate.setScale(2, RoundingMode.HALF_UP),
            bestAsset,
            bestReturn.setScale(2, RoundingMode.HALF_UP)
        );
    }

    private PositionDto toPositionDto(PortfolioPositionEntity entity) {
        BigDecimal mktPrice = getMarketPrice(entity.getSymbol()).setScale(8, RoundingMode.HALF_UP);
        BigDecimal valuation = entity.getTotalQuantity().multiply(mktPrice).setScale(8, RoundingMode.HALF_UP);
        BigDecimal unrealizedPnl = valuation.subtract(entity.getTotalCostBasisUsd()).setScale(8, RoundingMode.HALF_UP);
        BigDecimal unrealizedPct = entity.getTotalCostBasisUsd().compareTo(BigDecimal.ZERO) > 0
            ? unrealizedPnl.divide(entity.getTotalCostBasisUsd(), 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new PositionDto(
            entity.getSymbol(),
            entity.getTotalQuantity().setScale(8, RoundingMode.HALF_UP),
            entity.getAverageEntryPriceUsd().setScale(8, RoundingMode.HALF_UP),
            entity.getTotalCostBasisUsd().setScale(8, RoundingMode.HALF_UP),
            mktPrice,
            valuation,
            unrealizedPnl,
            unrealizedPct,
            entity.getRealizedPnlUsd().setScale(8, RoundingMode.HALF_UP)
        );
    }
}
