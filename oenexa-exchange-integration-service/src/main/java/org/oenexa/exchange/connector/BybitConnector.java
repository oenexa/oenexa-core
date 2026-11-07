package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BybitConnector extends AbstractExchangeConnector {
    public BybitConnector() {
        super(ExchangeId.BYBIT, "Bybit Spot", new BigDecimal("-0.01"), 28);
    }
}
