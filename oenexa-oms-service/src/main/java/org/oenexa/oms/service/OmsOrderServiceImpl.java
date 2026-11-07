package org.oenexa.oms.service;

import org.oenexa.oms.dto.*;
import org.oenexa.oms.entity.*;
import org.oenexa.oms.kafka.OmsEventPublisher;
import org.oenexa.oms.repository.OmsChildOrderRepository;
import org.oenexa.oms.repository.OmsExecutionRepository;
import org.oenexa.oms.repository.OmsOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OmsOrderServiceImpl implements OmsOrderService {

    private static final Logger log = LoggerFactory.getLogger(OmsOrderServiceImpl.class);

    private final OmsOrderRepository orderRepository;
    private final OmsChildOrderRepository childOrderRepository;
    private final OmsExecutionRepository executionRepository;
    private final OmsEventPublisher eventPublisher;

    private static final Map<String, BigDecimal> BENCHMARK_PRICES = Map.ofEntries(
        Map.entry("BTC-USDT", new BigDecimal("68450.00")),
        Map.entry("ETH-USDT", new BigDecimal("3550.00")),
        Map.entry("SOL-USDT", new BigDecimal("185.00")),
        Map.entry("BNB-USDT", new BigDecimal("590.00")),
        Map.entry("XRP-USDT", new BigDecimal("0.5500")),
        Map.entry("DOGE-USDT", new BigDecimal("0.1450")),
        Map.entry("ADA-USDT", new BigDecimal("0.4800")),
        Map.entry("AVAX-USDT", new BigDecimal("28.50")),
        Map.entry("DOT-USDT", new BigDecimal("7.20")),
        Map.entry("LINK-USDT", new BigDecimal("16.80")),
        Map.entry("ATOM-USDT", new BigDecimal("6.40")),
        Map.entry("TRX-USDT", new BigDecimal("0.1580")),
        Map.entry("MATIC-USDT", new BigDecimal("0.5200")),
        Map.entry("USDC-USDT", new BigDecimal("1.0000"))
    );

    public OmsOrderServiceImpl(
            OmsOrderRepository orderRepository,
            OmsChildOrderRepository childOrderRepository,
            OmsExecutionRepository executionRepository,
            OmsEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.childOrderRepository = childOrderRepository;
        this.executionRepository = executionRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public OrderResponseDto createOrder(CreateOrderRequest request) {
        String cleanSymbol = normalizeSymbol(request.symbol());
        String clientOrderId = request.clientOrderId() != null && !request.clientOrderId().isBlank()
            ? request.clientOrderId()
            : "CLI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        String[] parts = cleanSymbol.split("-");
        String baseCurrency = parts[0];
        String quoteCurrency = parts.length > 1 ? parts[1] : "USDT";

        BigDecimal estimatedPrice = request.price() != null && request.price().compareTo(BigDecimal.ZERO) > 0
            ? request.price()
            : BENCHMARK_PRICES.getOrDefault(cleanSymbol, new BigDecimal("100.00"));

        BigDecimal lockedAmount;
        String lockedCurrency;

        if (request.side() == OrderSide.BUY) {
            // Locking Quote Currency (USDT): Quantity * Price * 1.002 (fee buffer)
            lockedCurrency = quoteCurrency;
            lockedAmount = request.quantity().multiply(estimatedPrice).multiply(new BigDecimal("1.002"))
                .setScale(8, RoundingMode.HALF_UP);
        } else {
            // Locking Base Currency (BTC/ETH/etc.): Quantity
            lockedCurrency = baseCurrency;
            lockedAmount = request.quantity().setScale(8, RoundingMode.HALF_UP);
        }

        OmsOrderEntity order = new OmsOrderEntity();
        order.setId(UUID.randomUUID().toString());
        order.setClientOrderId(clientOrderId);
        order.setUserId(request.userId());
        order.setSymbol(cleanSymbol);
        order.setSide(request.side());
        order.setOrderType(request.orderType());
        order.setStatus(OmsOrderStatus.OPEN);
        order.setPrice(request.price());
        order.setStopPrice(request.stopPrice());
        order.setQuantity(request.quantity());
        order.setExecutedQuantity(BigDecimal.ZERO);
        order.setRemainingQuantity(request.quantity());
        order.setTotalFees(BigDecimal.ZERO);
        order.setLockedAmount(lockedAmount);
        order.setLockedCurrency(lockedCurrency);
        order.setIcebergVisibleQty(request.icebergVisibleQty());
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());

        OmsOrderEntity savedOrder = orderRepository.save(order);
        eventPublisher.publishOrderCreated(savedOrder);

        // If Market or standard Limit order, execute Smart Order Routing split across exchanges
        if (request.orderType() == OrderType.MARKET || request.orderType() == OrderType.LIMIT) {
            executeSorSplit(savedOrder, estimatedPrice);
        }

        return mapToDto(savedOrder);
    }

    private void executeSorSplit(OmsOrderEntity parentOrder, BigDecimal executionPrice) {
        BigDecimal totalQty = parentOrder.getQuantity();
        // Dynamic SOR venues: Binance (50%), OKX (30%), Coinbase (20%)
        String[] venues = new String[]{"BINANCE", "OKX", "COINBASE"};
        double[] ratios = totalQty.compareTo(new BigDecimal("2.0")) > 0
            ? new double[]{0.50, 0.30, 0.20}
            : new double[]{0.70, 0.30};

        BigDecimal totalExecuted = BigDecimal.ZERO;
        BigDecimal totalCost = BigDecimal.ZERO;
        BigDecimal totalFees = BigDecimal.ZERO;

        for (int i = 0; i < ratios.length; i++) {
            BigDecimal alloc = (i == ratios.length - 1)
                ? totalQty.subtract(totalExecuted)
                : totalQty.multiply(BigDecimal.valueOf(ratios[i])).setScale(6, RoundingMode.HALF_UP);

            BigDecimal venuePrice = executionPrice.multiply(BigDecimal.valueOf(1.0 + (i * 0.0001)))
                .setScale(4, RoundingMode.HALF_UP);
            BigDecimal cost = alloc.multiply(venuePrice);
            BigDecimal fee = cost.multiply(new BigDecimal("0.001")).setScale(6, RoundingMode.HALF_UP);

            OmsChildOrderEntity child = new OmsChildOrderEntity();
            child.setId(UUID.randomUUID().toString());
            child.setParentOrderId(parentOrder.getId());
            child.setExchangeId(venues[i]);
            child.setExternalOrderId("EXCH-" + venues[i] + "-" + UUID.randomUUID().toString().substring(0, 8));
            child.setAllocatedQuantity(alloc);
            child.setExecutedQuantity(alloc);
            child.setPrice(venuePrice);
            child.setStatus(OmsOrderStatus.FILLED);
            childOrderRepository.save(child);

            OmsExecutionEntity exec = new OmsExecutionEntity();
            exec.setId(UUID.randomUUID().toString());
            exec.setParentOrderId(parentOrder.getId());
            exec.setChildOrderId(child.getId());
            exec.setExchangeId(venues[i]);
            exec.setTradeId("TRD-" + UUID.randomUUID().toString().substring(0, 8));
            exec.setPrice(venuePrice);
            exec.setQuantity(alloc);
            exec.setFee(fee);
            exec.setFeeCurrency(parentOrder.getLockedCurrency());
            executionRepository.save(exec);

            totalExecuted = totalExecuted.add(alloc);
            totalCost = totalCost.add(cost);
            totalFees = totalFees.add(fee);
        }

        BigDecimal vwap = totalCost.divide(totalExecuted, 4, RoundingMode.HALF_UP);
        parentOrder.setExecutedQuantity(totalExecuted);
        parentOrder.setRemainingQuantity(BigDecimal.ZERO);
        parentOrder.setExecutedVwap(vwap);
        parentOrder.setTotalFees(totalFees);
        parentOrder.setStatus(OmsOrderStatus.FILLED);
        parentOrder.setUpdatedAt(Instant.now());

        orderRepository.save(parentOrder);
        eventPublisher.publishOrderRouted(parentOrder);
        eventPublisher.publishOrderFilled(parentOrder);
    }

    @Override
    public OrderResponseDto getOrder(String orderId) {
        OmsOrderEntity order = orderRepository.findById(orderId)
            .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));
        return mapToDto(order);
    }

    @Override
    public OrderResponseDto getOrderByClientOrderId(String clientOrderId) {
        OmsOrderEntity order = orderRepository.findByClientOrderId(clientOrderId)
            .orElseThrow(() -> new IllegalArgumentException("Order not found for clientOrderId: " + clientOrderId));
        return mapToDto(order);
    }

    @Override
    public List<OrderResponseDto> getOrdersByUser(String userId, OmsOrderStatus status) {
        List<OmsOrderEntity> list = status != null
            ? orderRepository.findByUserIdAndStatus(userId, status)
            : orderRepository.findByUserId(userId);

        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CancelOrderResponse cancelOrder(String orderId, String userId) {
        OmsOrderEntity order = orderRepository.findById(orderId)
            .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        if (!order.getUserId().equals(userId)) {
            throw new IllegalArgumentException("Unauthorized to cancel order belonging to another user");
        }

        if (order.getStatus() == OmsOrderStatus.FILLED || order.getStatus() == OmsOrderStatus.CANCELLED) {
            throw new IllegalStateException("Cannot cancel order in status: " + order.getStatus());
        }

        order.setStatus(OmsOrderStatus.CANCELLED);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        eventPublisher.publishOrderCancelled(order);
        return new CancelOrderResponse(order.getId(), order.getClientOrderId(), OmsOrderStatus.CANCELLED, "Order cancelled successfully");
    }

    @Override
    @Transactional
    public OrderResponseDto recordExecution(String parentOrderId, String childOrderId, String exchangeId, String tradeId, BigDecimal price, BigDecimal quantity, BigDecimal fee) {
        OmsOrderEntity order = orderRepository.findById(parentOrderId)
            .orElseThrow(() -> new IllegalArgumentException("Order not found: " + parentOrderId));

        OmsExecutionEntity exec = new OmsExecutionEntity();
        exec.setParentOrderId(parentOrderId);
        exec.setChildOrderId(childOrderId);
        exec.setExchangeId(exchangeId);
        exec.setTradeId(tradeId);
        exec.setPrice(price);
        exec.setQuantity(quantity);
        exec.setFee(fee);
        exec.setFeeCurrency(order.getLockedCurrency());
        executionRepository.save(exec);

        BigDecimal newExecuted = order.getExecutedQuantity().add(quantity);
        BigDecimal newRemaining = order.getQuantity().subtract(newExecuted);
        if (newRemaining.compareTo(BigDecimal.ZERO) < 0) {
            newRemaining = BigDecimal.ZERO;
        }

        order.setExecutedQuantity(newExecuted);
        order.setRemainingQuantity(newRemaining);
        order.setTotalFees(order.getTotalFees().add(fee));

        if (newRemaining.compareTo(BigDecimal.ZERO) == 0) {
            order.setStatus(OmsOrderStatus.FILLED);
            eventPublisher.publishOrderFilled(order);
        } else {
            order.setStatus(OmsOrderStatus.PARTIAL);
            eventPublisher.publishOrderPartiallyFilled(order);
        }

        order.setUpdatedAt(Instant.now());
        OmsOrderEntity saved = orderRepository.save(order);
        return mapToDto(saved);
    }

    private OrderResponseDto mapToDto(OmsOrderEntity order) {
        List<OmsChildOrderEntity> children = childOrderRepository.findByParentOrderId(order.getId());
        List<ChildOrderSummaryDto> childSummaries = children.stream()
            .map(c -> new ChildOrderSummaryDto(
                c.getId(),
                c.getExchangeId(),
                c.getAllocatedQuantity(),
                c.getExecutedQuantity(),
                c.getPrice(),
                c.getStatus()
            ))
            .collect(Collectors.toList());

        return new OrderResponseDto(
            order.getId(),
            order.getClientOrderId(),
            order.getUserId(),
            order.getSymbol(),
            order.getSide(),
            order.getOrderType(),
            order.getStatus(),
            order.getPrice(),
            order.getStopPrice(),
            order.getQuantity(),
            order.getExecutedQuantity(),
            order.getRemainingQuantity(),
            order.getExecutedVwap(),
            order.getTotalFees(),
            order.getLockedAmount(),
            order.getLockedCurrency(),
            childSummaries,
            order.getCreatedAt(),
            order.getUpdatedAt()
        );
    }

    private String normalizeSymbol(String symbol) {
        if (symbol == null) return "BTC-USDT";
        String s = symbol.trim().toUpperCase().replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }
}
