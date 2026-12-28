package org.oenexa.exchange.gridbot.persistence;

import org.oenexa.exchange.gridbot.dto.GridFillDto;
import org.oenexa.exchange.gridbot.engine.GridBotState;
import org.oenexa.exchange.gridbot.engine.MutableGridLevel;
import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.oenexa.exchange.gridbot.entity.GridBotFillEntity;
import org.oenexa.exchange.gridbot.entity.GridBotLevelEntity;
import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.BotStatus;
import org.oenexa.exchange.gridbot.model.GridSide;
import org.oenexa.exchange.gridbot.persistence.GridBotPersistenceStore.PersistedGridBot;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Bidirectional mapper between runtime {@link GridBotState} aggregates and JPA persistence entities.
 */
public final class GridBotStateMapper {

    public GridBotState fromEntities(PersistedGridBot persisted) {
        GridBotEntity e = persisted.bot();
        List<MutableGridLevel> restoredLevels = new ArrayList<>();
        for (GridBotLevelEntity le : persisted.levels()) {
            MutableGridLevel level = new MutableGridLevel(
                    le.getLevelIndex(),
                    le.getPrice().setScale(4, RoundingMode.HALF_UP),
                    GridSide.valueOf(le.getSide()),
                    le.getQuantity().setScale(6, RoundingMode.DOWN)
            );
            level.setFilled(le.isFilled());
            level.setPendingOrderId(le.getPendingOrderId());
            level.setPendingOrderSide(le.getPendingOrderSide() != null ? GridSide.valueOf(le.getPendingOrderSide()) : null);
            level.setLastOrderId(le.getLastOrderId());
            level.setLastFilledAt(le.getLastFilledAt());
            restoredLevels.add(level);
        }

        GridBotState state = new GridBotState(
                e.getId(),
                e.getName(),
                e.getSymbol(),
                BotMode.valueOf(e.getMode()),
                e.getLowerPrice().setScale(4, RoundingMode.HALF_UP),
                e.getUpperPrice().setScale(4, RoundingMode.HALF_UP),
                e.getGridCount(),
                e.getGridStep().setScale(4, RoundingMode.HALF_UP),
                e.getTotalInvestmentUsdt().setScale(2, RoundingMode.HALF_UP),
                e.getStopLossPrice() != null ? e.getStopLossPrice().setScale(4, RoundingMode.HALF_UP) : null,
                e.getTakeProfitPrice() != null ? e.getTakeProfitPrice().setScale(4, RoundingMode.HALF_UP) : null,
                e.getMaxDailyLossUsdt() != null ? e.getMaxDailyLossUsdt().setScale(2, RoundingMode.HALF_UP) : null,
                e.getLastPrice() != null ? e.getLastPrice().setScale(4, RoundingMode.HALF_UP) : null,
                e.getDailyPnlDate(),
                e.getCreatedAt(),
                restoredLevels
        );
        state.setStatus(BotStatus.valueOf(e.getStatus()));
        state.setBaseHeld(e.getBaseHeld());
        state.setCostBasisUsdt(e.getCostBasisUsdt());
        state.setQuoteAvailable(e.getQuoteAvailable());
        state.setRealizedPnlUsdt(e.getRealizedPnlUsdt());
        state.setDailyRealizedPnlUsdt(e.getDailyRealizedPnlUsdt());
        state.setTotalFills(e.getTotalFills());
        state.setLastTickAt(e.getLastTickAt());
        state.setLastError(e.getLastError());
        state.setConsecutiveTickFailures(e.getConsecutiveTickFailures());
        state.setUpdatedAt(e.getUpdatedAt());

        for (GridBotFillEntity fe : persisted.recentFills()) {
            state.getRecentFills().add(new GridFillDto(
                    fe.getId(),
                    fe.getBotId(),
                    fe.getGridIndex(),
                    GridSide.valueOf(fe.getSide()),
                    fe.getPrice().setScale(4, RoundingMode.HALF_UP),
                    fe.getQuantity().setScale(6, RoundingMode.HALF_UP),
                    fe.getQuoteValueUsdt().setScale(4, RoundingMode.HALF_UP),
                    fe.getRealizedProfitUsdt().setScale(4, RoundingMode.HALF_UP),
                    fe.getExchangeOrderId(),
                    fe.getExecutedAt()
            ));
        }
        return state;
    }

    public GridBotEntity toBotEntity(GridBotState state, String venueName) {
        GridBotEntity e = new GridBotEntity();
        e.setId(state.getId());
        e.setName(state.getName());
        e.setExchangeId(venueName);
        e.setSymbol(state.getSymbol());
        e.setMode(state.getMode().name());
        e.setStatus(state.getStatus().name());
        e.setLowerPrice(state.getLowerPrice());
        e.setUpperPrice(state.getUpperPrice());
        e.setGridCount(state.getGridCount());
        e.setGridStep(state.getGridStep());
        e.setTotalInvestmentUsdt(state.getTotalInvestmentUsdt());
        e.setStopLossPrice(state.getStopLossPrice());
        e.setTakeProfitPrice(state.getTakeProfitPrice());
        e.setMaxDailyLossUsdt(state.getMaxDailyLossUsdt());
        e.setLastPrice(state.getLastPrice());
        e.setBaseHeld(state.getBaseHeld());
        e.setCostBasisUsdt(state.getCostBasisUsdt());
        e.setQuoteAvailable(state.getQuoteAvailable());
        e.setRealizedPnlUsdt(state.getRealizedPnlUsdt());
        e.setDailyRealizedPnlUsdt(state.getDailyRealizedPnlUsdt());
        e.setDailyPnlDate(state.getDailyPnlDate());
        e.setTotalFills(state.getTotalFills());
        e.setLastTickAt(state.getLastTickAt());
        e.setLastError(state.getLastError());
        e.setConsecutiveTickFailures(state.getConsecutiveTickFailures());
        e.setCreatedAt(state.getCreatedAt());
        e.setUpdatedAt(state.getUpdatedAt());
        return e;
    }

    public List<GridBotLevelEntity> toLevelEntities(GridBotState state) {
        List<GridBotLevelEntity> entities = new ArrayList<>(state.getLevels().size());
        for (MutableGridLevel l : state.getLevels()) {
            GridBotLevelEntity le = new GridBotLevelEntity();
            le.setId(state.getId() + "_" + l.getIndex());
            le.setBotId(state.getId());
            le.setLevelIndex(l.getIndex());
            le.setPrice(l.getPrice());
            le.setSide(l.getSide().name());
            le.setQuantity(l.getQuantity());
            le.setFilled(l.isFilled());
            le.setPendingOrderId(l.getPendingOrderId());
            le.setPendingOrderSide(l.getPendingOrderSide() != null ? l.getPendingOrderSide().name() : null);
            le.setLastOrderId(l.getLastOrderId());
            le.setLastFilledAt(l.getLastFilledAt());
            entities.add(le);
        }
        return entities;
    }

    public GridBotFillEntity toFillEntity(GridFillDto fill) {
        GridBotFillEntity fe = new GridBotFillEntity();
        fe.setId(fill.id());
        fe.setBotId(fill.botId());
        fe.setGridIndex(fill.gridIndex());
        fe.setSide(fill.side().name());
        fe.setPrice(fill.price());
        fe.setQuantity(fill.quantity());
        fe.setQuoteValueUsdt(fill.quoteValueUsdt());
        fe.setRealizedProfitUsdt(fill.realizedProfitUsdt());
        fe.setExchangeOrderId(fill.exchangeOrderId());
        fe.setExecutedAt(fill.executedAt());
        return fe;
    }
}
