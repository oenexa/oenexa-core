package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;

import java.time.LocalDateTime;
import java.util.List;

public interface DeviceIntelligenceService {
    DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request);
    DeviceRiskEvaluationDto evaluateDeviceRisk(DeviceTelemetryRequest request);
    List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId);
    List<DeviceIntelligenceDto> getDeviceTelemetryByDeviceId(String deviceId);
    ImpossibleTravelResultDto checkImpossibleTravel(String customerId, Double newLat, Double newLon, LocalDateTime timestamp);
}
