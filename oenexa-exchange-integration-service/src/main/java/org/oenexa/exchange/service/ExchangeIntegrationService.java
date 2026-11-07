package org.oenexa.exchange.service;

import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.ExchangeId;

import java.math.BigDecimal;
import java.util.List;

public interface ExchangeIntegrationService {
    List<ExchangeStatusDto> getAllExchangeStatuses();
    ExchangeStatusDto getExchangeStatus(ExchangeId exchangeId);
    ExchangeTickerDto getTicker(ExchangeId exchangeId, String symbol);
    ExchangeOrderBookDto getOrderBook(ExchangeId exchangeId, String symbol, int depth);
    BigDecimal getPrice(ExchangeId exchangeId, String symbol);
    ExchangeOrderResponseDto placeOrder(ExchangeId exchangeId, ExchangeOrderRequestDto request);
    ExchangeOrderResponseDto cancelOrder(ExchangeId exchangeId, String exchangeOrderId, String symbol);
    List<ExchangeBalanceDto> getBalances(ExchangeId exchangeId);
    List<ExchangeTradeDto> getTradeHistory(ExchangeId exchangeId, String symbol, int limit);
    ExchangeCredentialsResponse registerCredentials(RegisterExchangeCredentialsRequest request);
    ExchangeCredentialsResponse validateAndActivate(String credentialsId);
    List<ExchangeCredentialsResponse> getCredentials(ExchangeId exchangeId);
}
