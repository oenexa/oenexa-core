package org.oenexa.portfolio.repository;

import org.oenexa.portfolio.entity.PortfolioLotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PortfolioLotRepository extends JpaRepository<PortfolioLotEntity, String> {
    
    @Query("SELECT l FROM PortfolioLotEntity l WHERE l.userId = :userId AND l.symbol = :symbol AND l.remainingQuantity > 0 ORDER BY l.purchasedAt ASC")
    List<PortfolioLotEntity> findOpenLotsFifo(@Param("userId") String userId, @Param("symbol") String symbol);

    List<PortfolioLotEntity> findByUserIdAndSymbol(String userId, String symbol);
}
