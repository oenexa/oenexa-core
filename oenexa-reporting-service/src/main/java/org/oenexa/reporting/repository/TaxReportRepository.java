package org.oenexa.reporting.repository;

import org.oenexa.reporting.entity.TaxAccountingMethod;
import org.oenexa.reporting.entity.TaxReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxReportRepository extends JpaRepository<TaxReportEntity, Long> {
    List<TaxReportEntity> findByUserId(String userId);
    Optional<TaxReportEntity> findByUserIdAndTaxYearAndAccountingMethod(String userId, Integer taxYear, TaxAccountingMethod accountingMethod);
}
