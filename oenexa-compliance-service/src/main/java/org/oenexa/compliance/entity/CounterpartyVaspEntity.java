package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.VaspLicensingStatus;

@Entity
@Table(name = "counterparty_vasps")
@Getter
@Setter
@NoArgsConstructor
public class CounterpartyVaspEntity extends AuditableEntity {

    @Column(name = "vasp_id", nullable = false, unique = true, length = 64)
    private String vaspId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "lei", length = 50)
    private String lei;

    @Column(name = "jurisdiction_country", nullable = false, length = 10)
    private String jurisdictionCountry;

    @Enumerated(EnumType.STRING)
    @Column(name = "licensing_status", nullable = false, length = 30)
    private VaspLicensingStatus licensingStatus = VaspLicensingStatus.LICENSED;

    @Column(name = "compliance_score", nullable = false)
    private int complianceScore = 80; // 0-100

    @Enumerated(EnumType.STRING)
    @Column(name = "travel_rule_protocol", nullable = false, length = 30)
    private TravelRuleProtocol travelRuleProtocol = TravelRuleProtocol.TRISA;

    @Column(name = "is_sanctioned", nullable = false)
    private boolean isSanctioned = false;

    @Column(name = "api_endpoint", length = 256)
    private String apiEndpoint;

    // Explicit Getters and Setters
    public String getVaspId() { return vaspId; }
    public void setVaspId(String vaspId) { this.vaspId = vaspId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }

    public String getLei() { return lei; }
    public void setLei(String lei) { this.lei = lei; }

    public String getJurisdictionCountry() { return jurisdictionCountry; }
    public void setJurisdictionCountry(String jurisdictionCountry) { this.jurisdictionCountry = jurisdictionCountry; }

    public VaspLicensingStatus getLicensingStatus() { return licensingStatus; }
    public void setLicensingStatus(VaspLicensingStatus licensingStatus) { this.licensingStatus = licensingStatus; }

    public int getComplianceScore() { return complianceScore; }
    public void setComplianceScore(int complianceScore) { this.complianceScore = complianceScore; }

    public TravelRuleProtocol getTravelRuleProtocol() { return travelRuleProtocol; }
    public void setTravelRuleProtocol(TravelRuleProtocol travelRuleProtocol) { this.travelRuleProtocol = travelRuleProtocol; }

    public boolean isSanctioned() { return isSanctioned; }
    public void setSanctioned(boolean sanctioned) { isSanctioned = sanctioned; }

    public String getApiEndpoint() { return apiEndpoint; }
    public void setApiEndpoint(String apiEndpoint) { this.apiEndpoint = apiEndpoint; }
}
