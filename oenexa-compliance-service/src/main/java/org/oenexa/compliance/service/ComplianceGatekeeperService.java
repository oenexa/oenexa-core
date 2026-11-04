package org.oenexa.compliance.service;

import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;

public interface ComplianceGatekeeperService {
    ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request);
}
