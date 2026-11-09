package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetProjectDetailsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AssetProjectDetailsRepository extends JpaRepository<AssetProjectDetailsEntity, Long> {
    Optional<AssetProjectDetailsEntity> findBySymbolIgnoreCase(String symbol);
}
