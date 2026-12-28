package org.oenexa.exchange.repository;

import org.oenexa.exchange.entity.GridBotLevelEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GridBotLevelRepository extends JpaRepository<GridBotLevelEntity, String> {
    List<GridBotLevelEntity> findByBotIdOrderByLevelIndexAsc(String botId);
    void deleteByBotId(String botId);
}
