package org.oenexa.exchange.connector;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.dto.ExchangeTradeDto;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;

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
