package org.oenexa.exchange.gridbot.repository;

import org.oenexa.exchange.gridbot.entity.BotEngineStateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BotEngineStateRepository extends JpaRepository<BotEngineStateEntity, String> {
}
