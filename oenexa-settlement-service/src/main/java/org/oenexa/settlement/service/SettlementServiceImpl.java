package org.oenexa.settlement.service;

import org.oenexa.settlement.dto.ExchangeObligationDto;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.oenexa.settlement.entity.ExchangeObligationEntity;
import org.oenexa.settlement.entity.ObligationStatus;
import org.oenexa.settlement.entity.SettlementStatus;
import org.oenexa.settlement.entity.TradeSettlementEntity;
import org.oenexa.settlement.kafka.SettlementEventPublisher;
import org.oenexa.settlement.repository.ExchangeObligationRepository;
import org.oenexa.settlement.repository.TradeSettlementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SettlementServiceImpl implements SettlementService {

    private static final Logger log = LoggerFactory.getLogger(SettlementServiceImpl.class);

    private final TradeSettlementRepository settlementRepository;
    private final ExchangeObligationRepository obligationRepository;
    private final SettlementEventPublisher eventPublisher;

    public SettlementServiceImpl(
            TradeSettlementRepository settlementRepository,
            ExchangeObligationRepository obligationRepository,
            SettlementEventPublisher eventPublisher) {
        this.settlementRepository = settlementRepository;
        this.obligationRepository = obligationRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public SettlementResponseDto settleTrade(SettleTradeRequest request) {
        // Idempotency check: prevent duplicate billing and double obligation accretion on Kafka retries
        var existingSettlement = settlementRepository.findByTradeId(request.tradeId());
        if (existingSettlement.isPresent()) {
            log.warn("Trade {} has already been settled (idempotency guard triggered). Returning existing record.", request.tradeId());
            return mapToDto(existingSettlement.get());
        }

        eventPublisher.publishSettlementStarted(request.tradeId(), request.orderId());

        String[] parts = request.symbol().split("-");
        String baseCurrency = parts[0];
        String quoteCurrency = parts.length > 1 ? parts[1] : "USDT";

        BigDecimal quoteAmount = request.price().multiply(request.quantity()).setScale(8, RoundingMode.HALF_UP);
        BigDecimal buyerFeeRate = request.buyerFeeRate() != null ? request.buyerFeeRate() : new BigDecimal("0.0010");
        BigDecimal sellerFeeRate = request.sellerFeeRate() != null ? request.sellerFeeRate() : new BigDecimal("0.0010");

        BigDecimal buyerFee = quoteAmount.multiply(buyerFeeRate).setScale(8, RoundingMode.HALF_UP);
        BigDecimal sellerFee = quoteAmount.multiply(sellerFeeRate).setScale(8, RoundingMode.HALF_UP);

        TradeSettlementEntity entity = new TradeSettlementEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setTradeId(request.tradeId());
        entity.setOrderId(request.orderId());
        entity.setBuyerUserId(request.buyerUserId());
        entity.setSellerUserId(request.sellerUserId());
        entity.setSymbol(request.symbol());
        entity.setBaseCurrency(baseCurrency);
        entity.setQuoteCurrency(quoteCurrency);
        entity.setPrice(request.price());
        entity.setQuantity(request.quantity());
        entity.setQuoteAmount(quoteAmount);
        entity.setBuyerFee(buyerFee);
        entity.setBuyerFeeCurrency(quoteCurrency);
        entity.setSellerFee(sellerFee);
        entity.setSellerFeeCurrency(quoteCurrency);
        entity.setIsExternalExchange(request.isExternalExchange() != null && request.isExternalExchange());
        entity.setExchangeId(request.exchangeId());
        entity.setStatus(SettlementStatus.SETTLED);
        entity.setSettledAt(Instant.now());
        entity.setCreatedAt(Instant.now());

        TradeSettlementEntity saved = settlementRepository.save(entity);

        // If external exchange routing was used, update exchange settlement obligation
        if (Boolean.TRUE.equals(request.isExternalExchange()) && request.exchangeId() != null) {
            updateExchangeObligation(request.exchangeId(), quoteCurrency, quoteAmount);
        }

        SettlementResponseDto response = mapToDto(saved);
        eventPublisher.publishSettlementCompleted(response);
        log.info("Settled trade {} for order {}: {} {} @ {} {}", 
            request.tradeId(), request.orderId(), request.quantity(), baseCurrency, request.price(), quoteCurrency);

        return response;
    }

    private void updateExchangeObligation(String exchangeId, String currency, BigDecimal amount) {
        ExchangeObligationEntity ob = obligationRepository.findByExchangeIdAndCurrency(exchangeId, currency)
            .orElseGet(() -> {
                ExchangeObligationEntity e = new ExchangeObligationEntity();
                e.setId(UUID.randomUUID().toString());
                e.setExchangeId(exchangeId);
                e.setCurrency(currency);
                e.setNetObligationAmount(BigDecimal.ZERO);
                e.setStatus(ObligationStatus.OPEN);
                return e;
            });

        ob.setNetObligationAmount(ob.getNetObligationAmount().add(amount));
        ob.setUpdatedAt(Instant.now());
        obligationRepository.save(ob);
    }

    @Override
    public SettlementResponseDto getSettlement(String settlementId) {
        TradeSettlementEntity entity = settlementRepository.findById(settlementId)
            .orElseThrow(() -> new IllegalArgumentException("Settlement record not found: " + settlementId));
        return mapToDto(entity);
    }

    @Override
    public SettlementResponseDto getSettlementByTradeId(String tradeId) {
        TradeSettlementEntity entity = settlementRepository.findByTradeId(tradeId)
            .orElseThrow(() -> new IllegalArgumentException("Settlement not found for trade: " + tradeId));
        return mapToDto(entity);
    }

    @Override
    public List<SettlementResponseDto> getSettlementsByUser(String userId) {
        return settlementRepository.findByBuyerUserIdOrSellerUserId(userId, userId).stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    @Override
    public List<ExchangeObligationDto> getExchangeObligations() {
        return obligationRepository.findAll().stream()
            .map(this::mapToObligationDto)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ExchangeObligationDto reconcileExchangeObligation(String exchangeId, String currency, BigDecimal clearAmount) {
        ExchangeObligationEntity ob = obligationRepository.findByExchangeIdAndCurrency(exchangeId, currency)
            .orElseThrow(() -> new IllegalArgumentException("No obligation record for " + exchangeId + " " + currency));

        BigDecimal remaining = ob.getNetObligationAmount().subtract(clearAmount);
        ob.setNetObligationAmount(remaining);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            ob.setStatus(ObligationStatus.CLEARED);
        } else {
            ob.setStatus(ObligationStatus.RECONCILED);
        }
        ob.setUpdatedAt(Instant.now());
        return mapToObligationDto(obligationRepository.save(ob));
    }

    private SettlementResponseDto mapToDto(TradeSettlementEntity e) {
        BigDecimal totalPlatformRevenue = e.getBuyerFee().add(e.getSellerFee());
        return new SettlementResponseDto(
            e.getId(),
            e.getTradeId(),
            e.getOrderId(),
            e.getBuyerUserId(),
            e.getSellerUserId(),
            e.getSymbol(),
            e.getBaseCurrency(),
            e.getQuoteCurrency(),
            e.getPrice(),
            e.getQuantity(),
            e.getQuoteAmount(),
            e.getBuyerFee(),
            e.getBuyerFeeCurrency(),
            e.getSellerFee(),
            e.getSellerFeeCurrency(),
            totalPlatformRevenue,
            e.getIsExternalExchange(),
            e.getExchangeId(),
            e.getStatus(),
            e.getSettledAt()
        );
    }

    private ExchangeObligationDto mapToObligationDto(ExchangeObligationEntity e) {
        return new ExchangeObligationDto(
            e.getExchangeId(),
            e.getCurrency(),
            e.getNetObligationAmount(),
            e.getStatus(),
            e.getUpdatedAt()
        );
    }
}
