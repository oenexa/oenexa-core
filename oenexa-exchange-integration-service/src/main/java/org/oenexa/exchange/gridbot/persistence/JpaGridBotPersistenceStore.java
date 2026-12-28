package org.oenexa.exchange.gridbot.persistence;

import org.oenexa.exchange.gridbot.entity.BotEngineStateEntity;
import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.oenexa.exchange.gridbot.entity.GridBotFillEntity;
import org.oenexa.exchange.gridbot.entity.GridBotLevelEntity;
import org.oenexa.exchange.gridbot.repository.BotEngineStateRepository;
import org.oenexa.exchange.gridbot.repository.GridBotFillRepository;
import org.oenexa.exchange.gridbot.repository.GridBotLevelRepository;
import org.oenexa.exchange.gridbot.repository.GridBotRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * JPA-backed implementation of {@link GridBotPersistenceStore} enabling restart-safe 24/7 operation.
 */
@Component
public class JpaGridBotPersistenceStore implements GridBotPersistenceStore {

    private final GridBotRepository botRepository;
    private final GridBotLevelRepository levelRepository;
    private final GridBotFillRepository fillRepository;
    private final BotEngineStateRepository engineStateRepository;

    public JpaGridBotPersistenceStore(
            GridBotRepository botRepository,
            GridBotLevelRepository levelRepository,
            GridBotFillRepository fillRepository,
            BotEngineStateRepository engineStateRepository
    ) {
        this.botRepository = botRepository;
        this.levelRepository = levelRepository;
        this.fillRepository = fillRepository;
        this.engineStateRepository = engineStateRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PersistedGridBot> loadAllBots() {
        return botRepository.findAll().stream()
                .map(bot -> new PersistedGridBot(
                        bot,
                        levelRepository.findByBotIdOrderByLevelIndexAsc(bot.getId()),
                        fillRepository.findTop50ByBotIdOrderByExecutedAtDesc(bot.getId())
                ))
                .toList();
    }

    @Override
    @Transactional
    public void saveBot(GridBotEntity bot, List<GridBotLevelEntity> levels, List<GridBotFillEntity> newFills) {
        botRepository.save(bot);
        levelRepository.saveAll(levels);
        if (!newFills.isEmpty()) {
            fillRepository.saveAll(newFills);
        }
    }

    @Override
    @Transactional
    public void deleteBot(String botId) {
        fillRepository.deleteByBotId(botId);
        levelRepository.deleteByBotId(botId);
        botRepository.deleteById(botId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BotEngineStateEntity> loadEngineState(String engineKey) {
        return engineStateRepository.findById(engineKey);
    }

    @Override
    @Transactional
    public void saveEngineState(BotEngineStateEntity state) {
        engineStateRepository.save(state);
    }
}
