package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "corporate_officers")
public class CorporateOfficerEntity extends AuditableEntity {

    @Column(name = "officer_id", nullable = false, unique = true)
    private String officerId;

    @Column(name = "business_id", nullable = false)
    private String businessId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "role", nullable = false, length = 64)
    private String role; // DIRECTOR, MANAGING_DIRECTOR, CEO, CFO, CHAIRMAN, SECRETARY

    @Column(name = "date_of_birth", length = 32)
    private String dateOfBirth;

    @Column(name = "nationality", length = 32)
    private String nationality;

    @Column(name = "residence_country", length = 32)
    private String residenceCountry;

    @Column(name = "identification_type", length = 32)
    private String identificationType;

    @Column(name = "identification_number", length = 64)
    private String identificationNumber;

    @Column(name = "is_pep")
    private boolean isPep = false;

    @Column(name = "is_sanction_listed")
    private boolean isSanctionListed = false;

    @Column(name = "is_disqualified")
    private boolean isDisqualified = false;

    @Column(name = "verification_status", length = 32)
    private String verificationStatus = "PENDING_REVIEW"; // VERIFIED, REJECTED, PENDING_REVIEW

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    public CorporateOfficerEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getOfficerId() { return officerId; }
    public void setOfficerId(String officerId) { this.officerId = officerId; }

    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }

    public String getResidenceCountry() { return residenceCountry; }
    public void setResidenceCountry(String residenceCountry) { this.residenceCountry = residenceCountry; }

    public String getIdentificationType() { return identificationType; }
    public void setIdentificationType(String identificationType) { this.identificationType = identificationType; }

    public String getIdentificationNumber() { return identificationNumber; }
    public void setIdentificationNumber(String identificationNumber) { this.identificationNumber = identificationNumber; }

    public boolean isPep() { return isPep; }
    public void setPep(boolean pep) { isPep = pep; }

    public boolean isSanctionListed() { return isSanctionListed; }
    public void setSanctionListed(boolean sanctionListed) { isSanctionListed = sanctionListed; }

    public boolean isDisqualified() { return isDisqualified; }
    public void setDisqualified(boolean disqualified) { isDisqualified = disqualified; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
}
