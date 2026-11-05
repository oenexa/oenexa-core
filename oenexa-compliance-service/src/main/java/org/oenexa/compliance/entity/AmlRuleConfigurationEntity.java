package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "aml_rule_configurations")
public class AmlRuleConfigurationEntity extends AuditableEntity {

    @Column(name = "rule_id", nullable = false, unique = true)
    private String ruleId;

    @Column(name = "rule_name", nullable = false)
    private String ruleName;

    @Enumerated(EnumType.STRING)
    @Column(name = "pattern_type", nullable = false)
    private AmlPatternType patternType;

    @Column(name = "threshold_amount", precision = 24, scale = 8)
    private BigDecimal thresholdAmount;

    @Column(name = "window_hours")
    private int windowHours = 24;

    @Column(name = "enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "severity", length = 20, nullable = false)
    private String severity = "HIGH";

    @Column(name = "description", length = 512)
    private String description;

    public AmlRuleConfigurationEntity() {
        super();
    }

    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public AmlPatternType getPatternType() { return patternType; }
    public void setPatternType(AmlPatternType patternType) { this.patternType = patternType; }

    public BigDecimal getThresholdAmount() { return thresholdAmount; }
    public void setThresholdAmount(BigDecimal thresholdAmount) { this.thresholdAmount = thresholdAmount; }

    public int getWindowHours() { return windowHours; }
    public void setWindowHours(int windowHours) { this.windowHours = windowHours; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
