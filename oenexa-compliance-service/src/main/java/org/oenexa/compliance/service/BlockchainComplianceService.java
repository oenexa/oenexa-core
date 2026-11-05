package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;

public interface BlockchainComplianceService {
    BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request);
    OnChainTransactionEvaluationResponse evaluateTransaction(OnChainTransactionEvaluationRequest request);
    BlockchainScreeningResponse getScreeningByWallet(String walletAddress);
}
