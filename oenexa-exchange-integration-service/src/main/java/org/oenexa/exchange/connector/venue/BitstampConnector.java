package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BitstampConnector extends AbstractExchangeConnector {
    public BitstampConnector() {
        super(ExchangeId.BITSTAMP, "Bitstamp Institutional", new BigDecimal("0.03"), 52);
    }
}
