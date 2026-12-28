package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class KuCoinConnector extends AbstractExchangeConnector {
    public KuCoinConnector() {
        super(ExchangeId.KUCOIN, "KuCoin Spot", new BigDecimal("0.02"), 42);
    }
}
