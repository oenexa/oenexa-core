package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.CounterpartyVaspEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CounterpartyVaspRepository extends JpaRepository<CounterpartyVaspEntity, Long> {
    Optional<CounterpartyVaspEntity> findByVaspId(String vaspId);
    List<CounterpartyVaspEntity> findByJurisdictionCountry(String jurisdictionCountry);
}
