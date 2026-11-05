package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.entity.AuditableEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "corporate_kyb")
public class CorporateKybEntity extends AuditableEntity {

    @Column(name = "business_id", nullable = false, unique = true)
    private String businessId;

    @Column(name = "company_registration_number", nullable = false)
    private String companyRegistrationNumber;

    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "jurisdiction", nullable = false, length = 10)
    private String jurisdiction;

    @Column(name = "trade_registry_name", length = 128)
    private String tradeRegistryName;

    @Column(name = "tax_id", length = 64)
    private String taxId;

    @Column(name = "incorporation_date", length = 32)
    private String incorporationDate;

    @Column(name = "registered_address", length = 512)
    private String registeredAddress;

    @Column(name = "business_type", length = 64)
    private String businessType;

    @Column(name = "industry_category", length = 64)
    private String industryCategory;

    @Column(name = "registration_verified")
    private boolean registrationVerified = false;

    @Column(name = "ubo_identified")
    private boolean uboIdentified = false;

    @Column(name = "directors_verified")
    private boolean directorsVerified = false;

    @Column(name = "documents_verified")
    private boolean documentsVerified = false;

    @Column(name = "ubo_details", length = 4096)
    private String uboDetails; // JSON or serialized tree of ownership > 25%

    @Column(name = "corporate_risk_rating", length = 30)
    private String corporateRiskRating = "LOW";

    @Column(name = "risk_score")
    private int riskScore = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision")
    private ComplianceDecision decision = ComplianceDecision.PENDING_REVIEW;

    @Column(name = "decision_reason", length = 1024)
    private String decisionReason;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;

    public CorporateKybEntity() {
        super();
        setCreatedAt(LocalDateTime.now());
        setUpdatedAt(LocalDateTime.now());
    }

    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }

    public String getCompanyRegistrationNumber() { return companyRegistrationNumber; }
    public void setCompanyRegistrationNumber(String companyRegistrationNumber) { this.companyRegistrationNumber = companyRegistrationNumber; }

    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }

    public String getJurisdiction() { return jurisdiction; }
    public void setJurisdiction(String jurisdiction) { this.jurisdiction = jurisdiction; }

    public String getTradeRegistryName() { return tradeRegistryName; }
    public void setTradeRegistryName(String tradeRegistryName) { this.tradeRegistryName = tradeRegistryName; }

    public String getTaxId() { return taxId; }
    public void setTaxId(String taxId) { this.taxId = taxId; }

    public String getIncorporationDate() { return incorporationDate; }
    public void setIncorporationDate(String incorporationDate) { this.incorporationDate = incorporationDate; }

    public String getRegisteredAddress() { return registeredAddress; }
    public void setRegisteredAddress(String registeredAddress) { this.registeredAddress = registeredAddress; }

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }

    public String getIndustryCategory() { return industryCategory; }
    public void setIndustryCategory(String industryCategory) { this.industryCategory = industryCategory; }

    public boolean isRegistrationVerified() { return registrationVerified; }
    public void setRegistrationVerified(boolean registrationVerified) { this.registrationVerified = registrationVerified; }

    public boolean isUboIdentified() { return uboIdentified; }
    public void setUboIdentified(boolean uboIdentified) { this.uboIdentified = uboIdentified; }

    public boolean isDirectorsVerified() { return directorsVerified; }
    public void setDirectorsVerified(boolean directorsVerified) { this.directorsVerified = directorsVerified; }

    public boolean isDocumentsVerified() { return documentsVerified; }
    public void setDocumentsVerified(boolean documentsVerified) { this.documentsVerified = documentsVerified; }

    public String getUboDetails() { return uboDetails; }
    public void setUboDetails(String uboDetails) { this.uboDetails = uboDetails; }

    public String getCorporateRiskRating() { return corporateRiskRating; }
    public void setCorporateRiskRating(String corporateRiskRating) { this.corporateRiskRating = corporateRiskRating; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public ComplianceDecision getDecision() { return decision; }
    public void setDecision(ComplianceDecision decision) { this.decision = decision; }

    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }

    public String getAuditSignature() { return auditSignature; }
    public void setAuditSignature(String auditSignature) { this.auditSignature = auditSignature; }
}
