package org.oenexa.compliance.service;

import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;

import java.util.List;

public interface ComplianceGatekeeperService {
    ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request);
    ComplianceEvaluationResult assessAccess(GoldenRuleEvaluationRequest request);
    List<GatekeeperEvaluationDto> getEvaluationsByCustomer(String customerId);
}
