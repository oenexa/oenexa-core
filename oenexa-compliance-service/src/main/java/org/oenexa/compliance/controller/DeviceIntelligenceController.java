package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;
import org.oenexa.compliance.service.DeviceIntelligenceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/device")
public class DeviceIntelligenceController {

    private final DeviceIntelligenceService deviceIntelligenceService;

    public DeviceIntelligenceController(DeviceIntelligenceService deviceIntelligenceService) {
        this.deviceIntelligenceService = deviceIntelligenceService;
    }

    @PostMapping("/telemetry")
    public ResponseEntity<ApiResponse<DeviceIntelligenceDto>> recordTelemetry(
            @Valid @RequestBody DeviceTelemetryRequest request) {
        DeviceIntelligenceDto dto = deviceIntelligenceService.recordDeviceTelemetry(request);
        return ResponseEntity.ok(ApiResponse.success("Device telemetry recorded successfully", dto));
    }

    @PostMapping("/evaluate-risk")
    public ResponseEntity<ApiResponse<DeviceRiskEvaluationDto>> evaluateRisk(
            @Valid @RequestBody DeviceTelemetryRequest request) {
        DeviceRiskEvaluationDto dto = deviceIntelligenceService.evaluateDeviceRisk(request);
        return ResponseEntity.ok(ApiResponse.success("Device risk evaluated successfully", dto));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> getCustomerTelemetry(
            @PathVariable String customerId) {
        List<DeviceIntelligenceDto> list = deviceIntelligenceService.getDeviceTelemetryByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Device telemetry retrieved", list));
    }

    public ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> getTelemetry(String customerId) {
        return getCustomerTelemetry(customerId);
    }

    @GetMapping("/{deviceId}")
    public ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> getDeviceTelemetry(
            @PathVariable String deviceId) {
        List<DeviceIntelligenceDto> list = deviceIntelligenceService.getDeviceTelemetryByDeviceId(deviceId);
        return ResponseEntity.ok(ApiResponse.success("Device telemetry retrieved", list));
    }

    @GetMapping("/customer/{customerId}/impossible-travel")
    public ResponseEntity<ApiResponse<ImpossibleTravelResultDto>> checkImpossibleTravel(
            @PathVariable String customerId,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lon) {
        ImpossibleTravelResultDto result = deviceIntelligenceService.checkImpossibleTravel(
                customerId, lat, lon, LocalDateTime.now()
        );
        return ResponseEntity.ok(ApiResponse.success("Impossible travel checked", result));
    }
}
