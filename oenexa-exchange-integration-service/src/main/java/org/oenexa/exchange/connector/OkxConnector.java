package org.oenexa.exchange.connector;

import org.oenexa.exchange.entity.ExchangeId;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class OkxConnector extends AbstractExchangeConnector {
    public OkxConnector() {
        super(ExchangeId.OKX, "OKX Global", new BigDecimal("0.01"), 31);
    }
}
