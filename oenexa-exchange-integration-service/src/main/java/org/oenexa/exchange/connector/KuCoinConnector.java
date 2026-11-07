package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class KuCoinConnector extends AbstractExchangeConnector {
    public KuCoinConnector() {
        super(ExchangeId.KUCOIN, "KuCoin Spot", new BigDecimal("0.02"), 42);
    }
}
