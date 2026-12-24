package org.oenexa.portfolio.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.portfolio.dto.PortfolioSummaryDto;
import org.oenexa.portfolio.dto.PositionDto;
import org.oenexa.portfolio.dto.RecordTradeLotRequest;
import org.oenexa.portfolio.entity.PortfolioLotEntity;
import org.oenexa.portfolio.entity.PortfolioPositionEntity;
import org.oenexa.portfolio.kafka.PortfolioEventPublisher;
import org.oenexa.portfolio.repository.PortfolioLotRepository;
import org.oenexa.portfolio.repository.PortfolioPositionRepository;

import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("oenexa-portfolio-service: Edge & Cache Branch Coverage for 100% JaCoCo")
class PortfolioFullCoverageTest {

    @Test
    @DisplayName("Given DynamicPortfolioPriceClient, when exercising null/blank, cache hit, stale cache fallback, and invalid responses, then all branches behave safely")
    void givenPriceClient_whenExercisingAllBranches_thenReturnsExpectedPrices() throws Exception {
        AtomicInteger callCount = new AtomicInteger(0);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/market/ticker", ex -> {
            int n = callCount.incrementAndGet();
            String body = switch (n) {
                case 1 -> "{\"price\":\"65000.00\"}";
                case 2 -> "{\"noPrice\":true}";
                case 3 -> "{\"price\":\"-5\"}";
                default -> {
                    ex.sendResponseHeaders(500, -1);
                    ex.close();
                    yield null;
                }
            };
            if (body != null) {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(bytes);
                }
            }
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            // Cover @Autowired 2-arg constructor
            DynamicPortfolioPriceClient defaultClient = new DynamicPortfolioPriceClient(baseUrl, 5000L);
            assertEquals(BigDecimal.ZERO, defaultClient.resolveUsdPrice(null, null));
            assertEquals(BigDecimal.TEN, defaultClient.resolveUsdPrice("  ", BigDecimal.TEN));
            assertEquals(BigDecimal.ONE, defaultClient.resolveUsdPrice("USDC", BigDecimal.ZERO));

            // 1. Live fetch + cache hit
            assertEquals(new BigDecimal("65000.00"), defaultClient.resolveUsdPrice("BTC-USDT", BigDecimal.ONE));
            assertEquals(new BigDecimal("65000.00"), defaultClient.resolveUsdPrice("BTC", BigDecimal.ONE));

            // 2. Stale cache fallback (ttl = -1 forces expiry on every read)
            DynamicPortfolioPriceClient shortTtlClient = new DynamicPortfolioPriceClient(
                    baseUrl, -1L, HttpClient.newHttpClient(), new ObjectMapper());
            // call 2: missing price -> fallback
            assertEquals(new BigDecimal("99"), shortTtlClient.resolveUsdPrice("ETH", new BigDecimal("99")));
            // call 3: negative price -> fallback null -> ZERO
            assertEquals(BigDecimal.ZERO, shortTtlClient.resolveUsdPrice("SOL", null));

            // Prime cache with fresh server response then fail to hit stale-cache return
            callCount.set(0);
            assertEquals(new BigDecimal("65000.00"), shortTtlClient.resolveUsdPrice("AVAX", BigDecimal.ONE));
            callCount.set(10); // next call returns 500 -> should return stale cached 65000.00
            assertEquals(new BigDecimal("65000.00"), shortTtlClient.resolveUsdPrice("AVAX", BigDecimal.ONE));
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given PortfolioServiceImpl edge cases (symbol normalization, zero qty, oversell, empty performance), when invoked, then all branches execute cleanly")
    void givenPortfolioServiceEdgeCases_whenInvoked_thenCoversAllBranches() {
        Map<String, PortfolioPositionEntity> posStore = new LinkedHashMap<>();
        List<PortfolioLotEntity> lotStore = new ArrayList<>();

        PortfolioPositionRepository posRepo = (PortfolioPositionRepository) Proxy.newProxyInstance(
                PortfolioPositionRepository.class.getClassLoader(),
                new Class<?>[]{PortfolioPositionRepository.class},
                (p, m, a) -> switch (m.getName()) {
                    case "findByUserIdAndSymbol" -> Optional.ofNullable(posStore.get(a[0] + ":" + a[1]));
                    case "findByUserId" -> posStore.values().stream()
                            .filter(e -> e.getUserId().equals(a[0])).toList();
                    case "save" -> {
                        PortfolioPositionEntity e = (PortfolioPositionEntity) a[0];
                        posStore.put(e.getUserId() + ":" + e.getSymbol(), e);
                        yield e;
                    }
                    default -> Optional.empty();
                }
        );
        PortfolioLotRepository lotRepo = (PortfolioLotRepository) Proxy.newProxyInstance(
                PortfolioLotRepository.class.getClassLoader(),
                new Class<?>[]{PortfolioLotRepository.class},
                (p, m, a) -> switch (m.getName()) {
                    case "save" -> {
                        PortfolioLotEntity lot = (PortfolioLotEntity) a[0];
                        if (!lotStore.contains(lot)) {
                            lotStore.add(lot);
                        }
                        yield lot;
                    }
                    case "findOpenLotsFifo" -> lotStore.stream()
                            .filter(l -> l.getUserId().equals(a[0]) && l.getSymbol().equals(a[1])
                                    && l.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0)
                            .toList();
                    default -> List.of();
                }
        );
        PortfolioEventPublisher noopPub = new PortfolioEventPublisher() {
            @Override public void publishPositionChanged(String userId, PositionDto position) {}
            @Override public void publishPortfolioUpdated(PortfolioSummaryDto summary) {}
        };

        PortfolioServiceImpl service = new PortfolioServiceImpl(posRepo, lotRepo, noopPub);

        // Symbol normalization & updateMarketPrice
        service.updateMarketPrice("BTC-USDT", new BigDecimal("70000"));
        service.updateMarketPrice("ETH/USDT", new BigDecimal("3500"));
        service.updateMarketPrice(null, new BigDecimal("1.00"));

        // Missing position lookup + empty portfolio summary & performance
        PositionDto missing = service.getPosition("u-empty", "SOL-USDT");
        assertEquals(BigDecimal.ZERO, missing.totalQuantity());
        var emptyPerf = service.getPortfolioPerformance("u-empty");
        assertEquals("NONE", emptyPerf.bestPerformingAsset());
        assertEquals(new BigDecimal("0.00"), emptyPerf.winRatePercent());

        // Zero-quantity BUY (covers avgPrice=0 branch) + unknown side (covers else-if false branch)
        service.recordTrade(new RecordTradeLotRequest("u1", "ETH/USDT", "BUY", BigDecimal.ZERO, new BigDecimal("3000")));
        service.recordTrade(new RecordTradeLotRequest("u1", "ETH/USDT", "HOLD", BigDecimal.ONE, new BigDecimal("3000")));

        // Multiple lots BUY then partial SELL (hits remainingToSell <= 0 break) then oversell (clamps newQty to 0)
        service.recordTrade(new RecordTradeLotRequest("u1", "BTC-USDT", "BUY", new BigDecimal("1.0"), new BigDecimal("60000")));
        service.recordTrade(new RecordTradeLotRequest("u1", "BTC-USDT", "BUY", new BigDecimal("1.0"), new BigDecimal("62000")));
        service.recordTrade(new RecordTradeLotRequest("u1", "BTC-USDT", "SELL", new BigDecimal("0.5"), new BigDecimal("70000")));
        service.recordTrade(new RecordTradeLotRequest("u1", "BTC-USDT", "SELL", new BigDecimal("5.0"), new BigDecimal("70000")));

        // Position now has totalQuantity==0 and realizedPnlUsd > 0; summary has 0 valuation & performance counts realized-only position
        var summary = service.getPortfolioSummary("u1");
        assertNotNull(summary);
        assertTrue(summary.allocations().isEmpty());

        // Add one losing position (unrealizedPnl < 0) so both profitable and unprofitable filter branches are covered
        service.updateMarketPrice("SOL", new BigDecimal("100"));
        service.recordTrade(new RecordTradeLotRequest("u1", "SOL-USDT", "BUY", new BigDecimal("1.0"), new BigDecimal("200")));
        var perf = service.getPortfolioPerformance("u1");
        assertEquals("BTC", perf.bestPerformingAsset());
        assertEquals(new BigDecimal("50.00"), perf.winRatePercent());
    }
}
