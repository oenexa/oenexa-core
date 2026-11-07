package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CoinbaseConnector extends AbstractExchangeConnector {
    public CoinbaseConnector() {
        super(ExchangeId.COINBASE, "Coinbase Advanced Trade", new BigDecimal("0.02"), 48);
    }
}
