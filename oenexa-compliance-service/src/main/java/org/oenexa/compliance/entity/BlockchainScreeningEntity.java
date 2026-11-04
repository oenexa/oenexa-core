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
}
