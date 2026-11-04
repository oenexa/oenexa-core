package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.service.DeviceIntelligenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/device")
@RequiredArgsConstructor
public class DeviceIntelligenceController {

    private final DeviceIntelligenceService deviceIntelligenceService;

    @PostMapping("/telemetry")
    public ResponseEntity<ApiResponse<DeviceIntelligenceDto>> recordTelemetry(
            @Valid @RequestBody DeviceTelemetryRequest request) {
        DeviceIntelligenceDto dto = deviceIntelligenceService.recordDeviceTelemetry(request);
        return ResponseEntity.ok(ApiResponse.success("Device telemetry recorded successfully", dto));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> getTelemetry(
            @PathVariable String customerId) {
        List<DeviceIntelligenceDto> list = deviceIntelligenceService.getDeviceTelemetryByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Device telemetry retrieved", list));
    }
}
