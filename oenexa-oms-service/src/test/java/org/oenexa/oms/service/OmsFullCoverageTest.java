package org.oenexa.oms.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.oms.controller.OmsOrderController;
import org.oenexa.oms.dto.CreateOrderRequest;
import org.oenexa.oms.entity.*;
import org.oenexa.oms.kafka.OmsEventPublisher;
import org.oenexa.oms.repository.OmsChildOrderRepository;
import org.oenexa.oms.repository.OmsExecutionRepository;
import org.oenexa.oms.repository.OmsOrderRepository;
import org.oenexa.oms.service.PreTradeRiskComplianceGate.PreTradeCheckRequest;

import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("oenexa-oms-service: Full Execution, Controller & Price Resolver Coverage for 100% JaCoCo")
class OmsFullCoverageTest {

    @Test
    @DisplayName("Given null kycTier in PreTradeRiskComplianceGate, when evaluated, then returns KYC_VERIFICATION_REQUIRED")
    void givenNullKycTier_whenEvaluatingPreTradeGate_thenRejects() {
        PreTradeRiskComplianceGate gate = new PreTradeRiskComplianceGate();
        var decision = gate.evaluate(new PreTradeCheckRequest("u1", null, true, true, 10, BigDecimal.TEN));
        assertFalse(decision.approved());
        assertEquals("KYC_VERIFICATION_REQUIRED", decision.reasonCode());
    }

    @Test
    @DisplayName("Given local market-data HttpServer, when resolving live price via DynamicMarketPriceResolver, then fetches, caches, and normalizes symbols")
    void givenLiveMarketDataServer_whenResolvingPrice_thenFetchesAndNormalizes() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/market/ticker", ex -> {
            byte[] resp = "{\"price\":\"67500.50\"}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            DynamicMarketPriceResolver resolver = new DynamicMarketPriceResolver(url, new ObjectMapper());
            assertEquals(new BigDecimal("67500.50"), resolver.resolvePrice("BTCUSDT"));
            assertEquals(new BigDecimal("67500.50"), resolver.resolvePrice(null));

            // Null-arg and default constructors
            assertNotNull(new DynamicMarketPriceResolver(null, null));
            assertNotNull(new DynamicMarketPriceResolver());

            // Missing price field + unreachable external oracle -> resilient fallback
            HttpServer emptyServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            emptyServer.createContext("/api/v1/market/ticker", ex -> {
                byte[] resp = "{}".getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, resp.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(resp);
                }
            });
            emptyServer.start();
            try {
                DynamicMarketPriceResolver fallbackResolver = new DynamicMarketPriceResolver(
                        "http://127.0.0.1:" + emptyServer.getAddress().getPort(), new ObjectMapper());
                var extField = DynamicMarketPriceResolver.class.getDeclaredField("externalOracleUrl");
                extField.setAccessible(true);
                extField.set(fallbackResolver, "http://127.0.0.1:1");
                assertEquals(new BigDecimal("100.00"), fallbackResolver.resolvePrice("UNKNOWN-USDT"));
            } finally {
                emptyServer.stop(0);
            }
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given OmsOrderServiceImpl and OmsOrderController, when executing getOrder, cancel errors, and partial/full/overfill recordExecution, then all paths succeed")
    void givenOmsOrderServiceAndController_whenExecutingAllEdgePaths_thenCoversAllBranches() {
        Map<String, OmsOrderEntity> orders = new LinkedHashMap<>();
        List<OmsChildOrderEntity> children = new ArrayList<>();
        List<OmsExecutionEntity> executions = new ArrayList<>();

        OmsOrderRepository orderRepo = (OmsOrderRepository) Proxy.newProxyInstance(
                OmsOrderRepository.class.getClassLoader(),
                new Class<?>[]{OmsOrderRepository.class},
                (p, m, a) -> switch (m.getName()) {
                    case "findById" -> Optional.ofNullable(orders.get(a[0]));
                    case "findByClientOrderId" -> orders.values().stream()
                            .filter(o -> Objects.equals(o.getClientOrderId(), a[0])).findFirst();
                    case "findByUserId" -> orders.values().stream()
                            .filter(o -> Objects.equals(o.getUserId(), a[0])).toList();
                    case "findByUserIdAndStatus" -> orders.values().stream()
                            .filter(o -> Objects.equals(o.getUserId(), a[0]) && o.getStatus() == a[1]).toList();
                    case "save" -> {
                        OmsOrderEntity e = (OmsOrderEntity) a[0];
                        if (e.getId() == null) {
                            e.setId(UUID.randomUUID().toString());
                        }
                        orders.put(e.getId(), e);
                        yield e;
                    }
                    default -> Optional.empty();
                }
        );
        OmsChildOrderRepository childRepo = (OmsChildOrderRepository) Proxy.newProxyInstance(
                OmsChildOrderRepository.class.getClassLoader(),
                new Class<?>[]{OmsChildOrderRepository.class},
                (p, m, a) -> switch (m.getName()) {
                    case "save" -> {
                        OmsChildOrderEntity c = (OmsChildOrderEntity) a[0];
                        if (c.getId() == null) c.setId(UUID.randomUUID().toString());
                        children.add(c);
                        yield c;
                    }
                    case "findByParentOrderId" -> children.stream()
                            .filter(c -> Objects.equals(c.getParentOrderId(), a[0])).toList();
                    default -> List.of();
                }
        );
        OmsExecutionRepository execRepo = (OmsExecutionRepository) Proxy.newProxyInstance(
                OmsExecutionRepository.class.getClassLoader(),
                new Class<?>[]{OmsExecutionRepository.class},
                (p, m, a) -> {
                    if ("save".equals(m.getName())) {
                        executions.add((OmsExecutionEntity) a[0]);
                        return a[0];
                    }
                    return null;
                }
        );
        OmsEventPublisher noopPub = new OmsEventPublisher() {
            @Override public void publishOrderCreated(OmsOrderEntity o) {}
            @Override public void publishOrderRouted(OmsOrderEntity o) {}
            @Override public void publishOrderPartiallyFilled(OmsOrderEntity o) {}
            @Override public void publishOrderFilled(OmsOrderEntity o) {}
            @Override public void publishOrderCancelled(OmsOrderEntity o) {}
            @Override public void publishOrderFailed(OmsOrderEntity o, String reason) {}
        };
        MarketPriceResolver fixedPrice = new MarketPriceResolver() {
            @Override public BigDecimal resolvePrice(String symbol) { return new BigDecimal("3000.00"); }
            @Override public void updatePrice(String symbol, BigDecimal price) {}
        };

        OmsOrderServiceImpl service = new OmsOrderServiceImpl(orderRepo, childRepo, execRepo, noopPub, fixedPrice);
        OmsOrderController controller = new OmsOrderController(service);

        // Create limit order using ETHUSDT (no hyphen) and null symbol fallback
        var created = service.createOrder(new CreateOrderRequest(
                "cid-edge-1", "user-1", "ETHUSDT", OrderSide.BUY, OrderType.LIMIT,
                new BigDecimal("2900.00"), null, new BigDecimal("2.0"), null
        ));
        assertNotNull(controller.getOrder(created.orderId()).getBody());
        assertEquals(1, service.getOrdersByUser("user-1", created.status()).size());

        // Reset executedQuantity to 0 to exercise PARTIAL fill -> overfill clamping -> FILLED
        OmsOrderEntity storedOrder = orders.get(created.orderId());
        storedOrder.setExecutedQuantity(BigDecimal.ZERO);
        storedOrder.setRemainingQuantity(new BigDecimal("2.0"));
        storedOrder.setStatus(OmsOrderStatus.OPEN);

        var partial = service.recordExecution(created.orderId(), "child-1", "BINANCE", "tr-1",
                new BigDecimal("2900.00"), new BigDecimal("0.5"), new BigDecimal("1.00"));
        assertEquals(OmsOrderStatus.PARTIAL, partial.status());

        var filled = service.recordExecution(created.orderId(), "child-2", "BINANCE", "tr-2",
                new BigDecimal("2900.00"), new BigDecimal("5.0"), new BigDecimal("2.00"));
        assertEquals(OmsOrderStatus.FILLED, filled.status());

        // Error branches: not found, unauthorized cancel, cancel already filled
        assertThrows(IllegalArgumentException.class, () -> service.getOrder("missing"));
        assertThrows(IllegalArgumentException.class, () -> service.getOrderByClientOrderId("missing-cid"));
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder("missing", "user-1"));
        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(created.orderId(), "wrong-user"));
        assertThrows(IllegalStateException.class, () -> service.cancelOrder(created.orderId(), "user-1"));
        assertThrows(IllegalArgumentException.class, () -> service.recordExecution(
                "missing", "c", "BINANCE", "t", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO));

        // Null clientOrderId + single-token symbol ("SOL") to cover default clientOrderId & quoteCurrency
        var autoCid = service.createOrder(new CreateOrderRequest(
                null, "user-1", "SOL", OrderSide.BUY, OrderType.MARKET,
                null, null, new BigDecimal("1.0"), null
        ));
        assertTrue(autoCid.clientOrderId().startsWith("CLI-"));

        // Cancel a fresh OPEN order then attempt double-cancel
        var fresh = service.createOrder(new CreateOrderRequest(
                "cid-edge-2", "user-1", null, OrderSide.SELL, OrderType.LIMIT,
                new BigDecimal("3100.00"), null, new BigDecimal("1.0"), null
        ));
        orders.get(fresh.orderId()).setStatus(OmsOrderStatus.OPEN);
        service.cancelOrder(fresh.orderId(), "user-1");
        assertThrows(IllegalStateException.class, () -> service.cancelOrder(fresh.orderId(), "user-1"));
    }
}
