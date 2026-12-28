package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BinanceConnector extends AbstractExchangeConnector {
    public BinanceConnector() {
        super(ExchangeId.BINANCE, "Binance Spot", BigDecimal.ZERO, 24);
    }
}
