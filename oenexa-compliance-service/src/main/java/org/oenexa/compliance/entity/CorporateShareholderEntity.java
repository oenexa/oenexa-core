package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "corporate_shareholders")
public class CorporateShareholderEntity extends AuditableEntity {

    @Column(name = "shareholder_id", nullable = false, unique = true)
    private String shareholderId;

    @Column(name = "business_id", nullable = false)
    private String businessId;

    @Column(name = "owner_entity_id", nullable = false)
    private String ownerEntityId;

    @Column(name = "owner_name", nullable = false)
    private String ownerName;

    @Column(name = "owner_type", nullable = false, length = 32)
    private String ownerType; // INDIVIDUAL, CORPORATE, TRUST, NOMINEE

    @Column(name = "direct_percentage", precision = 7, scale = 4, nullable = false)
    private BigDecimal directPercentage;

    @Column(name = "voting_rights_percentage", precision = 7, scale = 4)
    private BigDecimal votingRightsPercentage;

    @Column(name = "share_class", length = 32)
    private String shareClass;

    @Column(name = "is_nominee")
    private boolean isNominee = false;

    @Column(name = "jurisdiction", length = 10)
    private String jurisdiction;

    @Column(name = "is_pep")
    private boolean isPep = false;

    @Column(name = "is_sanction_listed")
    private boolean isSanctionListed = false;

    public CorporateShareholderEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getShareholderId() { return shareholderId; }
    public void setShareholderId(String shareholderId) { this.shareholderId = shareholderId; }

    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }

    public String getOwnerEntityId() { return ownerEntityId; }
    public void setOwnerEntityId(String ownerEntityId) { this.ownerEntityId = ownerEntityId; }

    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }

    public String getOwnerType() { return ownerType; }
    public void setOwnerType(String ownerType) { this.ownerType = ownerType; }

    public BigDecimal getDirectPercentage() { return directPercentage; }
    public void setDirectPercentage(BigDecimal directPercentage) { this.directPercentage = directPercentage; }

    public BigDecimal getVotingRightsPercentage() { return votingRightsPercentage; }
    public void setVotingRightsPercentage(BigDecimal votingRightsPercentage) { this.votingRightsPercentage = votingRightsPercentage; }

    public String getShareClass() { return shareClass; }
    public void setShareClass(String shareClass) { this.shareClass = shareClass; }

    public boolean isNominee() { return isNominee; }
    public void setNominee(boolean nominee) { isNominee = nominee; }

    public String getJurisdiction() { return jurisdiction; }
    public void setJurisdiction(String jurisdiction) { this.jurisdiction = jurisdiction; }

    public boolean isPep() { return isPep; }
    public void setPep(boolean pep) { isPep = pep; }

    public boolean isSanctionListed() { return isSanctionListed; }
    public void setSanctionListed(boolean sanctionListed) { isSanctionListed = sanctionListed; }
}
