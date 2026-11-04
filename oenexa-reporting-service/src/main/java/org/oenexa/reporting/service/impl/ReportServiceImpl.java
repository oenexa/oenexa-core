package org.oenexa.reporting.service.impl;

import org.oenexa.reporting.dto.*;
import org.oenexa.reporting.entity.*;
import org.oenexa.reporting.repository.InstitutionalAuditExportRepository;
import org.oenexa.reporting.repository.ProfitLossReportRepository;
import org.oenexa.reporting.repository.TaxReportRepository;
import org.oenexa.reporting.service.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReportServiceImpl implements ReportService {

    private final TaxReportRepository taxReportRepository;
    private final ProfitLossReportRepository profitLossReportRepository;
    private final InstitutionalAuditExportRepository institutionalAuditExportRepository;

    public ReportServiceImpl() {
        this.taxReportRepository = null;
        this.profitLossReportRepository = null;
        this.institutionalAuditExportRepository = null;
    }

    @Autowired
    public ReportServiceImpl(TaxReportRepository taxReportRepository,
                             ProfitLossReportRepository profitLossReportRepository,
                             InstitutionalAuditExportRepository institutionalAuditExportRepository) {
        this.taxReportRepository = taxReportRepository;
        this.profitLossReportRepository = profitLossReportRepository;
        this.institutionalAuditExportRepository = institutionalAuditExportRepository;
    }

    @Override
    @Transactional
    public TaxReportResponse generateTaxReport(GenerateTaxReportRequest request) {
        if (request == null || request.getUserId() == null || request.getTaxYear() == null
                || request.getTotalProceeds() == null || request.getTotalCostBasis() == null) {
            throw new IllegalArgumentException("Tax report request and mandatory financial fields must not be null");
        }

        BigDecimal capitalGains = request.getTotalProceeds().subtract(request.getTotalCostBasis());
        BigDecimal shortTermGains = request.getShortTermProceeds() != null && request.getShortTermCostBasis() != null
                ? request.getShortTermProceeds().subtract(request.getShortTermCostBasis())
                : capitalGains.multiply(new BigDecimal("0.60")).setScale(4, RoundingMode.HALF_UP);

        BigDecimal longTermGains = capitalGains.subtract(shortTermGains);

        BigDecimal taxRate = new BigDecimal("0.20"); // Standard 20% capital gains rate
        BigDecimal netTaxLiability = capitalGains.compareTo(BigDecimal.ZERO) > 0
                ? capitalGains.multiply(taxRate).setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency()
                : "USD";

        TaxAccountingMethod method = request.getAccountingMethod() != null
                ? request.getAccountingMethod()
                : TaxAccountingMethod.FIFO;

        TaxReportEntity entity = TaxReportEntity.builder()
                .userId(request.getUserId())
                .taxYear(request.getTaxYear())
                .accountingMethod(method)
                .totalProceeds(request.getTotalProceeds())
                .totalCostBasis(request.getTotalCostBasis())
                .capitalGains(capitalGains)
                .shortTermGains(shortTermGains)
                .longTermGains(longTermGains)
                .netTaxLiability(netTaxLiability)
                .currency(currency)
                .status(ReportStatus.GENERATED)
                .build();

        TaxReportEntity saved = taxReportRepository != null ? taxReportRepository.save(entity) : entity;
        return mapTaxReportToResponse(saved);
    }

    @Override
    public List<TaxReportResponse> getTaxReportsByUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be null or blank");
        }
        if (taxReportRepository == null) {
            return List.of();
        }
        return taxReportRepository.findByUserId(userId)
                .stream()
                .map(this::mapTaxReportToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProfitLossReportResponse generateProfitLossReport(GenerateProfitLossRequest request) {
        if (request == null || request.getUserId() == null || request.getRealizedPnl() == null
                || request.getTotalFeesPaid() == null || request.getTotalTrades() == null
                || request.getWinningTrades() == null) {
            throw new IllegalArgumentException("P&L request and required metrics must not be null");
        }

        int totalTrades = request.getTotalTrades();
        int winningTrades = Math.min(request.getWinningTrades(), totalTrades);
        int losingTrades = Math.max(0, totalTrades - winningTrades);

        BigDecimal winRate = totalTrades > 0
                ? BigDecimal.valueOf(winningTrades)
                .divide(BigDecimal.valueOf(totalTrades), 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal netProfit = request.getRealizedPnl().subtract(request.getTotalFeesPaid());

        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency()
                : "USD";

        ProfitLossReportEntity entity = ProfitLossReportEntity.builder()
                .userId(request.getUserId())
                .period(request.getPeriod() != null ? request.getPeriod() : ReportPeriod.MONTHLY)
                .startDate(request.getStartDate() != null ? request.getStartDate() : LocalDate.now().minusDays(30))
                .endDate(request.getEndDate() != null ? request.getEndDate() : LocalDate.now())
                .realizedPnl(request.getRealizedPnl())
                .unrealizedPnl(request.getUnrealizedPnl() != null ? request.getUnrealizedPnl() : BigDecimal.ZERO)
                .totalFeesPaid(request.getTotalFeesPaid())
                .winRate(winRate)
                .totalTrades(totalTrades)
                .winningTrades(winningTrades)
                .losingTrades(losingTrades)
                .netProfit(netProfit)
                .currency(currency)
                .build();

        ProfitLossReportEntity saved = profitLossReportRepository != null ? profitLossReportRepository.save(entity) : entity;
        return mapPnlToResponse(saved);
    }

    @Override
    public List<ProfitLossReportResponse> getProfitLossReportsByUser(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be null or blank");
        }
        if (profitLossReportRepository == null) {
            return List.of();
        }
        return profitLossReportRepository.findByUserId(userId)
                .stream()
                .map(this::mapPnlToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public InstitutionalAuditExportResponse requestAuditExport(RequestAuditExportRequest request) {
        if (request == null || request.getInstitutionName() == null || request.getRequestedBy() == null
                || request.getReportType() == null || request.getExportFormat() == null) {
            throw new IllegalArgumentException("Institutional audit export request must have all required attributes");
        }

        String exportId = "EXP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long recordCount = request.getRecordCount() != null ? request.getRecordCount() : 0L;

        String rawChecksumPayload = exportId + ":" + request.getInstitutionName() + ":" + request.getReportType()
                + ":" + request.getStartDate() + ":" + request.getEndDate() + ":" + recordCount;

        String checksumSha256 = computeHash("SHA-256", rawChecksumPayload);
        String downloadUrl = "/api/v1/reports/audit/download/" + exportId;

        InstitutionalAuditExportEntity entity = InstitutionalAuditExportEntity.builder()
                .exportId(exportId)
                .institutionName(request.getInstitutionName())
                .requestedBy(request.getRequestedBy())
                .exportFormat(request.getExportFormat())
                .reportType(request.getReportType())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .checksumSha256(checksumSha256)
                .downloadUrl(downloadUrl)
                .recordCount(recordCount)
                .status(ReportStatus.COMPLETED)
                .build();

        InstitutionalAuditExportEntity saved = institutionalAuditExportRepository != null
                ? institutionalAuditExportRepository.save(entity)
                : entity;

        return mapAuditExportToResponse(saved);
    }

    @Override
    public InstitutionalAuditExportResponse getAuditExport(String exportId) {
        if (exportId == null || exportId.isBlank()) {
            throw new IllegalArgumentException("exportId must not be null or blank");
        }
        if (institutionalAuditExportRepository == null) {
            return null;
        }
        return institutionalAuditExportRepository.findByExportId(exportId)
                .map(this::mapAuditExportToResponse)
                .orElse(null);
    }

    @Override
    public void generateFinancialReport() {
        // Legacy no-op
    }

    @Override
    public void generateTaxReport() {
        // Legacy no-op
    }

    @Override
    public void generateComplianceReport() {
        // Legacy no-op
    }

    @Override
    public String computeHash(String algorithm, String input) {
        if (input == null) {
            throw new IllegalArgumentException("input must not be null");
        }
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm : "SHA-256";
        try {
            MessageDigest digest = MessageDigest.getInstance(algo);
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to calculate hash checksum with algorithm: " + algo, e);
        }
    }

    private TaxReportResponse mapTaxReportToResponse(TaxReportEntity entity) {
        return TaxReportResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .userId(entity.getUserId())
                .taxYear(entity.getTaxYear())
                .accountingMethod(entity.getAccountingMethod())
                .totalProceeds(entity.getTotalProceeds())
                .totalCostBasis(entity.getTotalCostBasis())
                .capitalGains(entity.getCapitalGains())
                .shortTermGains(entity.getShortTermGains())
                .longTermGains(entity.getLongTermGains())
                .netTaxLiability(entity.getNetTaxLiability())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .build();
    }

    private ProfitLossReportResponse mapPnlToResponse(ProfitLossReportEntity entity) {
        return ProfitLossReportResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .userId(entity.getUserId())
                .period(entity.getPeriod())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .realizedPnl(entity.getRealizedPnl())
                .unrealizedPnl(entity.getUnrealizedPnl())
                .totalFeesPaid(entity.getTotalFeesPaid())
                .winRate(entity.getWinRate())
                .totalTrades(entity.getTotalTrades())
                .winningTrades(entity.getWinningTrades())
                .losingTrades(entity.getLosingTrades())
                .netProfit(entity.getNetProfit())
                .currency(entity.getCurrency())
                .build();
    }

    private InstitutionalAuditExportResponse mapAuditExportToResponse(InstitutionalAuditExportEntity entity) {
        return InstitutionalAuditExportResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .exportId(entity.getExportId())
                .institutionName(entity.getInstitutionName())
                .requestedBy(entity.getRequestedBy())
                .exportFormat(entity.getExportFormat())
                .reportType(entity.getReportType())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .checksumSha256(entity.getChecksumSha256())
                .downloadUrl(entity.getDownloadUrl())
                .recordCount(entity.getRecordCount())
                .status(entity.getStatus())
                .build();
    }
}
