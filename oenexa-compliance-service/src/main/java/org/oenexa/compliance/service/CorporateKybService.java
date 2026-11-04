package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;

public interface CorporateKybService {
    CorporateKybDto verifyBusiness(CorporateKybRequest request);
    CorporateKybDto getBusinessKyb(String businessId);
}
