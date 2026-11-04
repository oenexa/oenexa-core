package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;

public interface BlockchainComplianceService {
    BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request);
}
