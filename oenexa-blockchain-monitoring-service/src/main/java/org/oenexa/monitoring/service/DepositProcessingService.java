package org.oenexa.monitoring.service;

import org.oenexa.monitoring.dto.DepositTrackingResponse;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.dto.SimulateDepositRequest;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;

import java.util.List;

public interface DepositProcessingService {
    void registerAddress(RegisterMonitoredAddressRequest request);
    List<MonitoredAddressEntity> getUserAddresses(Long userId);

    DepositTrackingResponse processDetectedTransaction(DetectedTransactionDto tx);
    DepositTrackingResponse processSimulatedDeposit(SimulateDepositRequest request);

    DepositTrackingResponse getDepositByTxHash(String txHash);
    DepositTrackingResponse getDepositById(String depositId);
    List<DepositTrackingResponse> getDepositsByUser(Long userId);
    List<DepositTrackingResponse> getDepositsByStatus(DepositStatus status);

    DepositTrackingResponse updateDepositConfirmations(String txHash, long currentBlockNumber);
}
