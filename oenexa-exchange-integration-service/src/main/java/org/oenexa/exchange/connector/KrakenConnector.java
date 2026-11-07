package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class KrakenConnector extends AbstractExchangeConnector {
    public KrakenConnector() {
        super(ExchangeId.KRAKEN, "Kraken Pro", new BigDecimal("-0.01"), 35);
    }
}
