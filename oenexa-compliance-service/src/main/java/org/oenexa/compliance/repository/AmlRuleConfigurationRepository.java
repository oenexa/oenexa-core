package org.oenexa.compliance.repository;

import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.compliance.entity.AmlRuleConfigurationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmlRuleConfigurationRepository extends JpaRepository<AmlRuleConfigurationEntity, Long> {
    Optional<AmlRuleConfigurationEntity> findByRuleId(String ruleId);
    List<AmlRuleConfigurationEntity> findByPatternType(AmlPatternType patternType);
    List<AmlRuleConfigurationEntity> findByEnabledTrue();
}
