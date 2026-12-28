package org.oenexa.exchange.connector.venue;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.AbstractExchangeConnector;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BybitConnector extends AbstractExchangeConnector {
    public BybitConnector() {
        super(ExchangeId.BYBIT, "Bybit Spot", new BigDecimal("-0.01"), 28);
    }
}
