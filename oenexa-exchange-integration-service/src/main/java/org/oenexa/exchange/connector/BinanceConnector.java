package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BinanceConnector extends AbstractExchangeConnector {
    public BinanceConnector() {
        super(ExchangeId.BINANCE, "Binance Spot", BigDecimal.ZERO, 24);
    }
}
