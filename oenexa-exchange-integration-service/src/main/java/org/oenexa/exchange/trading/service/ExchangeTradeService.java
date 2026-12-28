package org.oenexa.exchange.trading.service;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.credentials.service.ExchangeCredentialsService;
import org.oenexa.exchange.messaging.kafka.ExchangeEventPublisher;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderEntity;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.oenexa.exchange.trading.repository.ExchangeOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Multi-exchange spot order execution, cancellation, balance retrieval, and order persistence service.
 */
@Service
public class ExchangeTradeService {

    private final ExchangeConnectorRegistry connectorRegistry;
    private final ExchangeCredentialsService credentialsService;
    private final ExchangeOrderRepository orderRepository;
    private final ExchangeEventPublisher eventPublisher;

    public ExchangeTradeService(
            ExchangeConnectorRegistry connectorRegistry,
            ExchangeCredentialsService credentialsService,
            ExchangeOrderRepository orderRepository,
            ExchangeEventPublisher eventPublisher
    ) {
        this.connectorRegistry = connectorRegistry;
        this.credentialsService = credentialsService;
        this.orderRepository = orderRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ExchangeOrderResponseDto placeOrder(ExchangeId exchangeId, ExchangeOrderRequestDto request) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        ExchangeCredentialsEntity credentials = credentialsService.findActiveCredentials(exchangeId);

        ExchangeOrderEntity entity = new ExchangeOrderEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setExchangeId(exchangeId);
        entity.setClientOrderId(request.clientOrderId());
        entity.setSymbol(request.symbol());
        entity.setSide(request.side());
        entity.setOrderType(request.orderType());
        entity.setPrice(request.price());
        entity.setQuantity(request.quantity());
        entity.setStatus(ExchangeOrderStatus.PENDING);
        orderRepository.save(entity);

        ExchangeOrderResponseDto response = connector.placeOrder(request, credentials);

        entity.setExchangeOrderId(response.exchangeOrderId());
        entity.setExecutedQuantity(response.executedQuantity());
        entity.setCumulativeQuoteQty(response.cumulativeQuoteQty());
        entity.setStatus(response.status());
        entity.setRawResponse(response.message());
        orderRepository.save(entity);

        eventPublisher.publishOrderPlaced(response);
        if (response.status() == ExchangeOrderStatus.FILLED) {
            eventPublisher.publishOrderFilled(response);
        }

        return response;
    }

    @Transactional
    public ExchangeOrderResponseDto cancelOrder(ExchangeId exchangeId, String exchangeOrderId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        ExchangeCredentialsEntity credentials = credentialsService.findActiveCredentials(exchangeId);

        ExchangeOrderResponseDto response = connector.cancelOrder(exchangeOrderId, symbol, credentials);

        Optional<ExchangeOrderEntity> orderOpt = orderRepository.findByExchangeIdAndExchangeOrderId(exchangeId, exchangeOrderId);
        orderOpt.ifPresent(order -> {
            order.setStatus(ExchangeOrderStatus.CANCELLED);
            orderRepository.save(order);
        });

        eventPublisher.publishOrderCancelled(response);
        return response;
    }

    public List<ExchangeBalanceDto> getBalances(ExchangeId exchangeId) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        ExchangeCredentialsEntity credentials = credentialsService.findActiveCredentials(exchangeId);
        return connector.getBalances(credentials);
    }
}
