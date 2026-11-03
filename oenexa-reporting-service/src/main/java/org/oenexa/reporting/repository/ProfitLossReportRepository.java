package org.oenexa.reporting.repository;

import org.oenexa.reporting.entity.ProfitLossReportEntity;
import org.oenexa.reporting.entity.ReportPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProfitLossReportRepository extends JpaRepository<ProfitLossReportEntity, Long> {
    List<ProfitLossReportEntity> findByUserId(String userId);
    Optional<ProfitLossReportEntity> findByUserIdAndPeriodAndStartDate(String userId, ReportPeriod period, LocalDate startDate);
}
