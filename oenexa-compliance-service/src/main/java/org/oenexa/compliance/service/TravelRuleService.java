package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;

import java.util.List;

public interface TravelRuleService {
    TravelRuleTransferDto initiateTravelRule(TravelRuleInitiateRequest request);
    TravelRuleTransferDto verifyTravelRule(TravelRuleVerificationRequest request);
    TravelRuleTransferDto getTransfer(String transferId);
    CounterpartyVaspDto getVasp(String vaspId);
    CounterpartyVaspDto registerVasp(CounterpartyVaspDto dto);
    List<CounterpartyVaspDto> listVasps();
}
