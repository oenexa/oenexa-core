package org.oenexa.exchange.gridbot.repository;

import org.oenexa.exchange.gridbot.entity.GridBotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GridBotRepository extends JpaRepository<GridBotEntity, String> {
}
