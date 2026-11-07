package org.oenexa.exchange.connector;

import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.entity.ExchangeId;

import java.math.BigDecimal;
import java.util.List;

public interface ExchangeConnector {
    ExchangeId getExchangeId();
    BigDecimal getPrice(String symbol);
    ExchangeTickerDto getTicker(String symbol);
    ExchangeOrderBookDto getOrderBook(String symbol, int depth);
    ExchangeOrderResponseDto placeOrder(ExchangeOrderRequestDto request, ExchangeCredentialsEntity credentials);
    ExchangeOrderResponseDto cancelOrder(String exchangeOrderId, String symbol, ExchangeCredentialsEntity credentials);
    List<ExchangeBalanceDto> getBalances(ExchangeCredentialsEntity credentials);
    List<ExchangeTradeDto> getTradeHistory(String symbol, int limit);
    boolean validateCredentials(ExchangeCredentialsEntity credentials);
    int checkLatency();
    boolean isWebSocketConnected();
}
