package org.oenexa.exchange.repository;

import org.oenexa.exchange.entity.BotEngineStateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BotEngineStateRepository extends JpaRepository<BotEngineStateEntity, String> {
}
