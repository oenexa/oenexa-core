package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;
import org.oenexa.compliance.service.DeviceIntelligenceService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceIntelligenceControllerTest {

    private FakeDeviceIntelligenceService fakeService;
    private DeviceIntelligenceController controller;

    @BeforeEach
    void setUp() {
        fakeService = new FakeDeviceIntelligenceService();
        controller = new DeviceIntelligenceController(fakeService);
    }

    @Test
    @DisplayName("Given valid telemetry request, When recordTelemetry called, Then 200 OK with DTO is returned")
    void testRecordTelemetry() {
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-100", "cust-100", "fp-hw", "fp-br", "macOS",
                false, false, false, false, false
        );

        ResponseEntity<ApiResponse<DeviceIntelligenceDto>> response = controller.recordTelemetry(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().deviceId()).isEqualTo("dev-100");
    }

    @Test
    @DisplayName("Given valid telemetry request, When evaluateRisk called, Then 200 OK with evaluation is returned")
    void testEvaluateRisk() {
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-eval", "cust-eval", "fp-hw", "fp-br", "Windows",
                false, false, false, false, false
        );

        ResponseEntity<ApiResponse<DeviceRiskEvaluationDto>> response = controller.evaluateRisk(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().deviceTrustScore()).isEqualTo(1000);
    }

    @Test
    @DisplayName("Given customer ID, When getCustomerTelemetry called, Then 200 OK with list is returned")
    void testGetCustomerTelemetry() {
        ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> response = controller.getCustomerTelemetry("cust-100");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given device ID, When getDeviceTelemetry called, Then 200 OK with list is returned")
    void testGetDeviceTelemetry() {
        ResponseEntity<ApiResponse<List<DeviceIntelligenceDto>>> response = controller.getDeviceTelemetry("dev-100");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given customer coordinates, When checkImpossibleTravel called, Then 200 OK with travel result is returned")
    void testCheckImpossibleTravel() {
        ResponseEntity<ApiResponse<ImpossibleTravelResultDto>> response = controller.checkImpossibleTravel("cust-100", 51.5074, -0.1278);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().customerId()).isEqualTo("cust-100");
    }

    // Zero-Mock Fake Service for Controller Testing
    static class FakeDeviceIntelligenceService implements DeviceIntelligenceService {
        @Override
        public DeviceIntelligenceDto recordDeviceTelemetry(DeviceTelemetryRequest request) {
            return new DeviceIntelligenceDto(
                    request.deviceId(), request.customerId(), request.deviceFingerprint(),
                    request.browserFingerprint(), request.os(), false, false, false, false, false,
                    1000, LocalDateTime.now()
            );
        }

        @Override
        public DeviceRiskEvaluationDto evaluateDeviceRisk(DeviceTelemetryRequest request) {
            return new DeviceRiskEvaluationDto(
                    request.deviceId(), request.customerId(), 1000, "LOW", "ALLOW",
                    false, false, false, false, false,
                    List.of("Clean"), "SIG-TEST", LocalDateTime.now()
            );
        }

        @Override
        public List<DeviceIntelligenceDto> getDeviceTelemetryByCustomer(String customerId) {
            return List.of(new DeviceIntelligenceDto(
                    "d-1", customerId, "fp", "br", "Linux", false, false, false, false, false,
                    900, LocalDateTime.now()
            ));
        }

        @Override
        public List<DeviceIntelligenceDto> getDeviceTelemetryByDeviceId(String deviceId) {
            return List.of(new DeviceIntelligenceDto(
                    deviceId, "c-1", "fp", "br", "Linux", false, false, false, false, false,
                    900, LocalDateTime.now()
            ));
        }

        @Override
        public ImpossibleTravelResultDto checkImpossibleTravel(String customerId, Double newLat, Double newLon, LocalDateTime timestamp) {
            return new ImpossibleTravelResultDto(
                    customerId, "USA", "NYC", 40.71, -74.00,
                    "GBR", "London", newLat, newLon,
                    5570.0, 1.0, 5570.0, true, false, "CRITICAL", "STEP_UP_BIOMETRIC",
                    timestamp != null ? timestamp : LocalDateTime.now()
            );
        }
    }
}
