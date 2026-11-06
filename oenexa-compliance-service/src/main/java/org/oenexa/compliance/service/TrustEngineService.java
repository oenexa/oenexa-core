package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;

public interface TrustEngineService {
    TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request);
    TrustScoreResponse getTrustProfile(String customerId);
    TrustScoreResponse evaluateTrustDynamically(String customerId);
}
