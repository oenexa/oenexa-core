package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;

import java.util.List;

public interface DeviceIntelligenceService {
    DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request);
    List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId);
}
