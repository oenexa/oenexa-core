package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class OkxConnector extends AbstractExchangeConnector {
    public OkxConnector() {
        super(ExchangeId.OKX, "OKX Global", new BigDecimal("0.01"), 31);
    }
}
