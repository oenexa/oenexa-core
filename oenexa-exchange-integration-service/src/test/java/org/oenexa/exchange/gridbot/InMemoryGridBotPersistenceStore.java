package org.oenexa.exchange.gridbot;

import org.oenexa.exchange.gridbot.entity.BotEngineStateEntity;
import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.oenexa.exchange.gridbot.entity.GridBotFillEntity;
import org.oenexa.exchange.gridbot.entity.GridBotLevelEntity;
import org.oenexa.exchange.gridbot.persistence.GridBotPersistenceStore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic in-memory fake of {@link GridBotPersistenceStore} (Zero-Mockito).
 */
public class InMemoryGridBotPersistenceStore implements GridBotPersistenceStore {

    private final Map<String, GridBotEntity> bots = new ConcurrentHashMap<>();
    private final Map<String, List<GridBotLevelEntity>> levelsByBot = new ConcurrentHashMap<>();
    private final Map<String, List<GridBotFillEntity>> fillsByBot = new ConcurrentHashMap<>();
    private final Map<String, BotEngineStateEntity> engineStates = new ConcurrentHashMap<>();

    @Override
    public List<PersistedGridBot> loadAllBots() {
        List<PersistedGridBot> out = new ArrayList<>();
        for (GridBotEntity bot : bots.values()) {
            List<GridBotLevelEntity> levels = new ArrayList<>(levelsByBot.getOrDefault(bot.getId(), List.of()));
            levels.sort(Comparator.comparingInt(GridBotLevelEntity::getLevelIndex));
            List<GridBotFillEntity> fills = new ArrayList<>(fillsByBot.getOrDefault(bot.getId(), List.of()));
            fills.sort(Comparator.comparing(GridBotFillEntity::getExecutedAt).reversed());
            if (fills.size() > 50) {
                fills = fills.subList(0, 50);
            }
            out.add(new PersistedGridBot(bot, levels, fills));
        }
        return out;
    }

    @Override
    public void saveBot(GridBotEntity bot, List<GridBotLevelEntity> levels, List<GridBotFillEntity> newFills) {
        bots.put(bot.getId(), bot);
        levelsByBot.put(bot.getId(), new ArrayList<>(levels));
        if (!newFills.isEmpty()) {
            fillsByBot.computeIfAbsent(bot.getId(), k -> new ArrayList<>()).addAll(newFills);
        }
    }

    @Override
    public void deleteBot(String botId) {
        bots.remove(botId);
        levelsByBot.remove(botId);
        fillsByBot.remove(botId);
    }

    @Override
    public Optional<BotEngineStateEntity> loadEngineState(String engineKey) {
        return Optional.ofNullable(engineStates.get(engineKey));
    }

    @Override
    public void saveEngineState(BotEngineStateEntity state) {
        engineStates.put(state.getEngineKey(), state);
    }
}
