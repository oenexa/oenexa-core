package org.oenexa.exchange.repository;

import org.oenexa.exchange.entity.GridBotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface GridBotRepository extends JpaRepository<GridBotEntity, String> {
}
