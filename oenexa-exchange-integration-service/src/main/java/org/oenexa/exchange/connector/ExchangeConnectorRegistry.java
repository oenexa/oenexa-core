package org.oenexa.exchange.connector;

import org.oenexa.exchange.common.model.ExchangeId;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class ExchangeConnectorRegistry {

    private final Map<ExchangeId, ExchangeConnector> connectors = new EnumMap<>(ExchangeId.class);

    public ExchangeConnectorRegistry(List<ExchangeConnector> connectorList) {
        for (ExchangeConnector connector : connectorList) {
            connectors.put(connector.getExchangeId(), connector);
        }
    }

    public ExchangeConnector getConnector(ExchangeId exchangeId) {
        ExchangeConnector connector = connectors.get(exchangeId);
        if (connector == null) {
            throw new IllegalArgumentException("Unsupported exchange connector: " + exchangeId);
        }
        return connector;
    }

    public Optional<ExchangeConnector> findConnector(ExchangeId exchangeId) {
        return Optional.ofNullable(connectors.get(exchangeId));
    }

    public List<ExchangeConnector> getAllConnectors() {
        return List.copyOf(connectors.values());
    }
}
