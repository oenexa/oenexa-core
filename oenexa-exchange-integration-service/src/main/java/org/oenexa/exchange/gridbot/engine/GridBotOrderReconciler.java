package org.oenexa.exchange.gridbot.engine;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import org.oenexa.exchange.connector.venue.BitgetConnector;
import org.oenexa.exchange.credentials.entity.ExchangeCredentialsEntity;
import org.oenexa.exchange.gridbot.dto.GridFillDto;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.GridSide;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Handles Spot Grid Bot order submission, live order-status reconciliation,
 * inventory/PnL fill accounting, and best-effort order cancellation on Bitget.
 */
public final class GridBotOrderReconciler {

    private static final Logger log = LoggerFactory.getLogger(GridBotOrderReconciler.class);

    private final BitgetConnector bitgetConnector;

    public GridBotOrderReconciler(BitgetConnector bitgetConnector) {
        this.bitgetConnector = bitgetConnector;
    }

    public ExchangeCredentialsEntity buildCredentials(GridBotState state) {
        ExchangeCredentialsEntity creds = new ExchangeCredentialsEntity();
        creds.setExchangeId(ExchangeId.BITGET);
        creds.setIsTestnet(state.getMode() == BotMode.PAPER);
        return creds;
    }

    public void reconcilePendingOrders(
            GridBotState state,
            ExchangeCredentialsEntity creds,
            Instant now,
            List<GridFillDto> newFills
    ) {
        List<MutableGridLevel> levels = state.getLevels();
        for (int idx = 0; idx < levels.size(); idx++) {
            MutableGridLevel level = levels.get(idx);
            if (level.getPendingOrderId() == null) {
                continue;
            }
            String orderId = level.getPendingOrderId();
            ExchangeOrderResponseDto statusResp = bitgetConnector.getOrderStatus(orderId, state.getSymbol(), creds);
            if (statusResp.status() == ExchangeOrderStatus.FILLED) {
                BigDecimal fillPrice = statusResp.executedVwap().compareTo(BigDecimal.ZERO) > 0
                        ? statusResp.executedVwap().setScale(4, RoundingMode.HALF_UP)
                        : level.getPrice();
                BigDecimal fillQty = statusResp.executedQuantity().compareTo(BigDecimal.ZERO) > 0
                        ? statusResp.executedQuantity().setScale(6, RoundingMode.DOWN)
                        : level.getQuantity();
                GridSide orderSide = level.getPendingOrderSide() != null ? level.getPendingOrderSide() : level.getSide();
                level.setPendingOrderId(null);
                level.setPendingOrderSide(null);
                if (orderSide == GridSide.BUY) {
                    applyBuyFill(state, idx, level, fillPrice, fillQty, orderId, now, newFills);
                } else {
                    applySellFill(state, idx, level, fillPrice, fillQty, orderId, now, newFills);
                }
            } else if (statusResp.status() == ExchangeOrderStatus.CANCELLED
                    || statusResp.status() == ExchangeOrderStatus.REJECTED
                    || statusResp.status() == ExchangeOrderStatus.EXPIRED) {
                level.setPendingOrderId(null);
                level.setPendingOrderSide(null);
            }
        }
    }

    public void evaluateGridCrossings(
            GridBotState state,
            BigDecimal price,
            ExchangeCredentialsEntity creds,
            Instant now,
            List<GridFillDto> newFills
    ) {
        List<MutableGridLevel> levels = state.getLevels();

        // Evaluate BUY levels crossed downward (buy at level[i], arm SELL at level[i+1])
        for (int idx = 0; idx < levels.size(); idx++) {
            MutableGridLevel level = levels.get(idx);
            if (level.getSide() == GridSide.BUY && !level.isFilled() && level.getPendingOrderId() == null
                    && price.compareTo(level.getPrice()) <= 0) {
                BigDecimal quoteCost = level.getPrice().multiply(level.getQuantity()).setScale(4, RoundingMode.HALF_UP);
                if (state.getQuoteAvailable().compareTo(quoteCost) >= 0 && level.getQuantity().compareTo(BigDecimal.ZERO) > 0) {
                    ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.BUY, level.getQuantity(), level.getPrice(), creds);
                    if (resp.status() == ExchangeOrderStatus.FILLED) {
                        applyBuyFill(state, idx, level, level.getPrice(), level.getQuantity(), resp.exchangeOrderId(), now, newFills);
                    } else {
                        level.setPendingOrderId(resp.exchangeOrderId());
                        level.setPendingOrderSide(GridSide.BUY);
                        level.setLastOrderId(resp.exchangeOrderId());
                    }
                }
            }
        }

        // Evaluate SELL levels crossed upward (sell at level[i], re-arm BUY at level[i-1])
        for (int idx = 0; idx < levels.size(); idx++) {
            MutableGridLevel level = levels.get(idx);
            if (level.getSide() == GridSide.SELL && !level.isFilled() && level.getPendingOrderId() == null
                    && price.compareTo(level.getPrice()) >= 0) {
                if (state.getBaseHeld().compareTo(level.getQuantity()) >= 0 && level.getQuantity().compareTo(BigDecimal.ZERO) > 0) {
                    ExchangeOrderResponseDto resp = submitGridOrder(state, OrderSide.SELL, level.getQuantity(), level.getPrice(), creds);
                    if (resp.status() == ExchangeOrderStatus.FILLED) {
                        applySellFill(state, idx, level, level.getPrice(), level.getQuantity(), resp.exchangeOrderId(), now, newFills);
                    } else {
                        level.setPendingOrderId(resp.exchangeOrderId());
                        level.setPendingOrderSide(GridSide.SELL);
                        level.setLastOrderId(resp.exchangeOrderId());
                    }
                }
            }
        }
    }

    public void cancelPendingOrders(GridBotState state) {
        ExchangeCredentialsEntity creds = buildCredentials(state);
        for (MutableGridLevel level : state.getLevels()) {
            if (level.getPendingOrderId() != null) {
                String orderId = level.getPendingOrderId();
                try {
                    bitgetConnector.cancelOrder(orderId, state.getSymbol(), creds);
                } catch (RuntimeException e) {
                    log.warn("Best-effort cancel failed for bot {} order {}: {}", state.getId(), orderId, e.getMessage());
                }
                level.setPendingOrderId(null);
                level.setPendingOrderSide(null);
            }
        }
    }

    private ExchangeOrderResponseDto submitGridOrder(
            GridBotState state,
            OrderSide side,
            BigDecimal quantity,
            BigDecimal price,
            ExchangeCredentialsEntity creds
    ) {
        String clientOrderId = "grid_" + state.getId() + "_" + UUID.randomUUID().toString().substring(0, 8);
        ExchangeOrderRequestDto req = new ExchangeOrderRequestDto(
                clientOrderId,
                state.getSymbol(),
                side,
                OrderType.LIMIT,
                price,
                quantity
        );
        return bitgetConnector.placeOrder(req, creds);
    }

    private void applyBuyFill(
            GridBotState state,
            int idx,
            MutableGridLevel level,
            BigDecimal fillPrice,
            BigDecimal fillQty,
            String exchangeOrderId,
            Instant now,
            List<GridFillDto> newFills
    ) {
        BigDecimal quoteCost = fillPrice.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        state.setQuoteAvailable(state.getQuoteAvailable().subtract(quoteCost).max(BigDecimal.ZERO));
        state.setBaseHeld(state.getBaseHeld().add(fillQty));
        state.setCostBasisUsdt(state.getCostBasisUsdt().add(quoteCost));

        level.setFilled(true);
        level.setPendingOrderId(null);
        level.setPendingOrderSide(null);
        level.setLastOrderId(exchangeOrderId);
        level.setLastFilledAt(now);

        if (idx + 1 < state.getLevels().size()) {
            MutableGridLevel upper = state.getLevels().get(idx + 1);
            if (upper.getPendingOrderId() == null) {
                upper.setSide(GridSide.SELL);
                upper.setFilled(false);
            }
        }

        GridFillDto fill = new GridFillDto(
                UUID.randomUUID().toString(),
                state.getId(),
                level.getIndex(),
                GridSide.BUY,
                fillPrice,
                fillQty,
                quoteCost,
                BigDecimal.ZERO,
                exchangeOrderId,
                now
        );
        state.recordFill(fill);
        newFills.add(fill);
    }

    private void applySellFill(
            GridBotState state,
            int idx,
            MutableGridLevel level,
            BigDecimal fillPrice,
            BigDecimal fillQty,
            String exchangeOrderId,
            Instant now,
            List<GridFillDto> newFills
    ) {
        BigDecimal quoteProceeds = fillPrice.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal avgCostPerUnit = state.getBaseHeld().compareTo(BigDecimal.ZERO) > 0
                ? state.getCostBasisUsdt().divide(state.getBaseHeld(), 6, RoundingMode.HALF_UP)
                : fillPrice.subtract(state.getGridStep());
        BigDecimal soldCost = avgCostPerUnit.multiply(fillQty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal profit = quoteProceeds.subtract(soldCost).setScale(4, RoundingMode.HALF_UP);

        state.setBaseHeld(state.getBaseHeld().subtract(fillQty).max(BigDecimal.ZERO));
        state.setCostBasisUsdt(state.getCostBasisUsdt().subtract(soldCost).max(BigDecimal.ZERO));
        state.setQuoteAvailable(state.getQuoteAvailable().add(quoteProceeds));
        state.setRealizedPnlUsdt(state.getRealizedPnlUsdt().add(profit));
        state.setDailyRealizedPnlUsdt(state.getDailyRealizedPnlUsdt().add(profit));

        level.setFilled(true);
        level.setPendingOrderId(null);
        level.setPendingOrderSide(null);
        level.setLastOrderId(exchangeOrderId);
        level.setLastFilledAt(now);

        if (idx - 1 >= 0) {
            MutableGridLevel lower = state.getLevels().get(idx - 1);
            if (lower.getPendingOrderId() == null) {
                lower.setSide(GridSide.BUY);
                lower.setFilled(false);
            }
        }

        GridFillDto fill = new GridFillDto(
                UUID.randomUUID().toString(),
                state.getId(),
                level.getIndex(),
                GridSide.SELL,
                fillPrice,
                fillQty,
                quoteProceeds,
                profit,
                exchangeOrderId,
                now
        );
        state.recordFill(fill);
        newFills.add(fill);
    }
}
