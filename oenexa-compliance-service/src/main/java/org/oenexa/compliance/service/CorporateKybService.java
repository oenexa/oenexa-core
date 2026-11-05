package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;

import java.util.List;

public interface CorporateKybService {
    CorporateKybDto verifyBusiness(CorporateKybRequest request);
    CorporateKybDto getBusinessKyb(String businessId);
    CorporateKybDto onboardBusiness(CorporateKybRequest request);
    CorporateTreeSummaryDto traverseCorporateTree(String businessId);
    CorporateOfficerDto addOfficer(CorporateOfficerDto dto);
    List<CorporateOfficerDto> getOfficers(String businessId);
    CorporateShareholderDto addShareholder(CorporateShareholderDto dto);
    List<CorporateShareholderDto> getShareholders(String businessId);
    CorporateDocumentDto addDocument(CorporateDocumentDto dto);
    List<CorporateDocumentDto> getDocuments(String businessId);
    CorporateKybDto evaluateBusinessDecision(String businessId);
}
