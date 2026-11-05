package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.BlockchainClusterType;
import org.oenexa.compliance.dto.ComplianceAction;

@Entity
@Table(name = "blockchain_screenings")
@Getter
@Setter
@NoArgsConstructor
public class BlockchainScreeningEntity extends AuditableEntity {

    @Column(name = "screening_id", nullable = false, unique = true)
    private String screeningId;

    @Column(name = "wallet_address", nullable = false)
    private String walletAddress;

    @Column(name = "network", nullable = false, length = 30)
    private String network;

    @Column(name = "risk_score", nullable = false)
    private int riskScore = 0; // 0-100

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", nullable = false)
    private BlockchainRiskCategory riskCategory = BlockchainRiskCategory.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private ComplianceAction action = ComplianceAction.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "cluster_type", nullable = false)
    private BlockchainClusterType clusterType = BlockchainClusterType.CLEAN_RETAIL;

    @Column(name = "direct_exposure_pct", nullable = false)
    private double directExposurePct = 0.0;

    @Column(name = "indirect_exposure_pct", nullable = false)
    private double indirectExposurePct = 0.0;

    @Column(name = "hops_count", nullable = false)
    private int hopsCount = 1;

    @Column(name = "has_mixer_exposure")
    private boolean hasMixerExposure = false;

    @Column(name = "has_darknet_exposure")
    private boolean hasDarknetExposure = false;

    @Column(name = "has_sanction_exposure")
    private boolean hasSanctionExposure = false;

    @Column(name = "has_ransomware_exposure")
    private boolean hasRansomwareExposure = false;

    @Column(name = "blocked")
    private boolean blocked = false;

    @Column(name = "cluster_label", length = 100)
    private String clusterLabel;

    @Column(name = "exposure_breakdown", length = 1000)
    private String exposureBreakdown;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;

    @Column(name = "customer_id", length = 64)
    private String customerId;

    // Explicit Getters and Setters
    public String getScreeningId() { return screeningId; }
    public void setScreeningId(String screeningId) { this.screeningId = screeningId; }

    public String getWalletAddress() { return walletAddress; }
    public void setWalletAddress(String walletAddress) { this.walletAddress = walletAddress; }

    public String getNetwork() { return network; }
    public void setNetwork(String network) { this.network = network; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public BlockchainRiskCategory getRiskCategory() { return riskCategory; }
    public void setRiskCategory(BlockchainRiskCategory riskCategory) { this.riskCategory = riskCategory; }

    public ComplianceAction getAction() { return action; }
    public void setAction(ComplianceAction action) { this.action = action; }

    public BlockchainClusterType getClusterType() { return clusterType; }
    public void setClusterType(BlockchainClusterType clusterType) { this.clusterType = clusterType; }

    public double getDirectExposurePct() { return directExposurePct; }
    public void setDirectExposurePct(double directExposurePct) { this.directExposurePct = directExposurePct; }

    public double getIndirectExposurePct() { return indirectExposurePct; }
    public void setIndirectExposurePct(double indirectExposurePct) { this.indirectExposurePct = indirectExposurePct; }

    public int getHopsCount() { return hopsCount; }
    public void setHopsCount(int hopsCount) { this.hopsCount = hopsCount; }

    public boolean isHasMixerExposure() { return hasMixerExposure; }
    public void setHasMixerExposure(boolean hasMixerExposure) { this.hasMixerExposure = hasMixerExposure; }

    public boolean isHasDarknetExposure() { return hasDarknetExposure; }
    public void setHasDarknetExposure(boolean hasDarknetExposure) { this.hasDarknetExposure = hasDarknetExposure; }

    public boolean isHasSanctionExposure() { return hasSanctionExposure; }
    public void setHasSanctionExposure(boolean hasSanctionExposure) { this.hasSanctionExposure = hasSanctionExposure; }

    public boolean isHasRansomwareExposure() { return hasRansomwareExposure; }
    public void setHasRansomwareExposure(boolean hasRansomwareExposure) { this.hasRansomwareExposure = hasRansomwareExposure; }

    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }

    public String getClusterLabel() { return clusterLabel; }
    public void setClusterLabel(String clusterLabel) { this.clusterLabel = clusterLabel; }

    public String getExposureBreakdown() { return exposureBreakdown; }
    public void setExposureBreakdown(String exposureBreakdown) { this.exposureBreakdown = exposureBreakdown; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }

    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
}
