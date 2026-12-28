package org.oenexa.exchange.bot;

import org.oenexa.exchange.entity.BotEngineStateEntity;
import org.oenexa.exchange.entity.GridBotEntity;
import org.oenexa.exchange.entity.GridBotFillEntity;
import org.oenexa.exchange.entity.GridBotLevelEntity;

import java.util.List;
import java.util.Optional;

/**
 * Persistence abstraction for 24/7 self-hosted Grid Bot state and fail-closed engine recovery.
 */
public interface GridBotPersistenceStore {

    List<PersistedGridBot> loadAllBots();

    void saveBot(GridBotEntity bot, List<GridBotLevelEntity> levels, List<GridBotFillEntity> newFills);

    void deleteBot(String botId);

    Optional<BotEngineStateEntity> loadEngineState(String engineKey);

    void saveEngineState(BotEngineStateEntity state);

    record PersistedGridBot(
            GridBotEntity bot,
            List<GridBotLevelEntity> levels,
            List<GridBotFillEntity> recentFills
    ) {}
}
