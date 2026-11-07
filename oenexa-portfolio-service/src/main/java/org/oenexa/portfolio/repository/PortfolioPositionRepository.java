package org.oenexa.portfolio.repository;

import org.oenexa.portfolio.entity.PortfolioPositionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PortfolioPositionRepository extends JpaRepository<PortfolioPositionEntity, String> {
    List<PortfolioPositionEntity> findByUserId(String userId);
    Optional<PortfolioPositionEntity> findByUserIdAndSymbol(String userId, String symbol);
}
