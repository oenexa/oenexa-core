package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class KrakenConnector extends AbstractExchangeConnector {
    public KrakenConnector() {
        super(ExchangeId.KRAKEN, "Kraken Pro", new BigDecimal("-0.01"), 35);
    }
}
