package org.oenexa.settlement.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.oenexa.settlement.entity.ExchangeObligationEntity;
import org.oenexa.settlement.entity.TradeSettlementEntity;
import org.oenexa.settlement.kafka.SettlementEventPublisher;
import org.oenexa.settlement.repository.ExchangeObligationRepository;
import org.oenexa.settlement.repository.TradeSettlementRepository;
import org.oenexa.settlement.service.SettlementReconciliationService.SettlementLeg;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("oenexa-settlement-service: Full Edge & Error Branch Coverage for 100% JaCoCo")
class SettlementFullCoverageTest {

    @Test
    @DisplayName("Given single-token symbol, null fee rates, and missing IDs, when invoking SettlementServiceImpl, then defaults and error paths execute cleanly")
    void givenEdgeCases_whenInvokingSettlementService_thenCoversAllBranches() {
        Map<String, TradeSettlementEntity> store = new LinkedHashMap<>();

        TradeSettlementRepository settlementRepo = (TradeSettlementRepository) Proxy.newProxyInstance(
                TradeSettlementRepository.class.getClassLoader(),
                new Class<?>[]{TradeSettlementRepository.class},
                (p, m, a) -> switch (m.getName()) {
                    case "findByTradeId" -> store.values().stream()
                            .filter(e -> e.getTradeId().equals(a[0])).findFirst();
                    case "findById" -> Optional.ofNullable(store.get(a[0]));
                    case "save" -> {
                        TradeSettlementEntity e = (TradeSettlementEntity) a[0];
                        store.put(e.getId(), e);
                        yield e;
                    }
                    default -> Optional.empty();
                }
        );
        ExchangeObligationRepository obRepo = (ExchangeObligationRepository) Proxy.newProxyInstance(
                ExchangeObligationRepository.class.getClassLoader(),
                new Class<?>[]{ExchangeObligationRepository.class},
                (p, m, a) -> "findByExchangeIdAndCurrency".equals(m.getName()) ? Optional.empty() : List.of()
        );
        SettlementEventPublisher noopPub = new SettlementEventPublisher() {
            @Override public void publishSettlementStarted(String tradeId, String orderId) {}
            @Override public void publishSettlementCompleted(SettlementResponseDto response) {}
        };

        SettlementServiceImpl service = new SettlementServiceImpl(settlementRepo, obRepo, noopPub);

        // Single-part symbol (defaults quoteCurrency to USDT) + null fee rates (defaults to 0.0010)
        var res = service.settleTrade(new SettleTradeRequest(
                "t-edge-1", "o-edge-1", "buyer-1", "seller-1", "BTC",
                new BigDecimal("50000"), new BigDecimal("1"), null, null, null, null
        ));
        assertEquals("USDT", res.quoteCurrency());
        String savedId = store.keySet().iterator().next();
        assertNotNull(service.getSettlement(savedId));

        assertThrows(IllegalArgumentException.class, () -> service.getSettlement("missing-id"));
        assertThrows(IllegalArgumentException.class, () -> service.getSettlementByTradeId("missing-trade"));
        assertThrows(IllegalArgumentException.class,
                () -> service.reconcileExchangeObligation("BINANCE", "USDT", BigDecimal.TEN));
    }

    @Test
    @DisplayName("Given null leg, blank currency, and null debit/credit/tradeId in SettlementReconciliationService, when reconciling, then validates and handles nulls cleanly")
    void givenNullAndBlankLegs_whenReconcilingBatch_thenCoversAllBranches() {
        SettlementReconciliationService recon = new SettlementReconciliationService();

        var res = recon.reconcileBatch("batch-nulls", List.of(
                new SettlementLeg(null, "USDT", null, new BigDecimal("10")),
                new SettlementLeg("t-2", "USDT", new BigDecimal("10"), null)
        ));
        assertTrue(res.balanced());

        List<SettlementLeg> listWithNull = new ArrayList<>();
        listWithNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> recon.reconcileBatch("b1", listWithNull));
        assertThrows(IllegalArgumentException.class, () -> recon.reconcileBatch("b1", List.of(
                new SettlementLeg("t1", null, BigDecimal.ONE, BigDecimal.ZERO))));
        assertThrows(IllegalArgumentException.class, () -> recon.reconcileBatch("b1", List.of(
                new SettlementLeg("t1", "  ", BigDecimal.ONE, BigDecimal.ZERO))));
    }
}
