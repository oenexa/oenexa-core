package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CoinbaseConnector extends AbstractExchangeConnector {
    public CoinbaseConnector() {
        super(ExchangeId.COINBASE, "Coinbase Advanced Trade", new BigDecimal("0.02"), 48);
    }
}
