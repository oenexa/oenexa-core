package org.oenexa.settlement.service;

import org.oenexa.settlement.dto.ExchangeObligationDto;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;

import java.math.BigDecimal;
import java.util.List;

public interface SettlementService {
    SettlementResponseDto settleTrade(SettleTradeRequest request);
    SettlementResponseDto getSettlement(String settlementId);
    SettlementResponseDto getSettlementByTradeId(String tradeId);
    List<SettlementResponseDto> getSettlementsByUser(String userId);
    List<ExchangeObligationDto> getExchangeObligations();
    ExchangeObligationDto reconcileExchangeObligation(String exchangeId, String currency, BigDecimal clearAmount);
}
