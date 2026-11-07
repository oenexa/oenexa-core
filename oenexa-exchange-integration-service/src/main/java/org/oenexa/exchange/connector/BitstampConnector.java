package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BitstampConnector extends AbstractExchangeConnector {
    public BitstampConnector() {
        super(ExchangeId.BITSTAMP, "Bitstamp Institutional", new BigDecimal("0.03"), 52);
    }
}
