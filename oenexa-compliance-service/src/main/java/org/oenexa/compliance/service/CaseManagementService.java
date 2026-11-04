package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.ComplianceCaseDto;

import java.util.List;

public interface CaseManagementService {
    ComplianceCaseDto createCase(String customerId, String priority, String reason);
    ComplianceCaseDto progressCase(CaseActionRequest request);
    ComplianceCaseDto getCase(String caseId);
    List<ComplianceCaseDto> getCasesByCustomer(String customerId);
}
