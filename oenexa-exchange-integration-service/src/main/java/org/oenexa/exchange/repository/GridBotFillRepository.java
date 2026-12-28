package org.oenexa.exchange.repository;

import org.oenexa.exchange.entity.GridBotFillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GridBotFillRepository extends JpaRepository<GridBotFillEntity, String> {
    List<GridBotFillEntity> findTop50ByBotIdOrderByExecutedAtDesc(String botId);
    void deleteByBotId(String botId);
}
