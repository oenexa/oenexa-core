package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceEventPublisher;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceIntelligenceRepository;
import org.oenexa.compliance.service.impl.DeviceIntelligenceServiceImpl;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceIntelligenceServiceTest {

    private FakeDeviceIntelligenceRepository fakeRepo;
    private FakeDeviceEventPublisher fakePublisher;
    private DeviceIntelligenceService deviceService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeRepo = new FakeDeviceIntelligenceRepository();
        fakePublisher = new FakeDeviceEventPublisher();
        deviceService = new DeviceIntelligenceServiceImpl(
                fakeRepo,
                new HaversineGeoEngine(),
                new DeviceRiskEngine(),
                fakePublisher
        );
    }

    @Test
    @DisplayName("Given clean browser telemetry, When recordDeviceTelemetry is called, Then score is 1000 and telemetry event is published")
    void testRecordDeviceTelemetry_Clean() {
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-clean", "cust-1", "fp-hw-1", "fp-br-1", "Windows 11", false, false, false, false, false
        );

        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(request);

        assertThat(dto.deviceTrustScore()).isEqualTo(1000);
        assertThat(dto.isEmulator()).isFalse();
        assertThat(dto.riskRating()).isEqualTo("LOW");
        assertThat(dto.recommendation()).isEqualTo("ALLOW");
        assertThat(dto.auditSignature()).isNotNull();
        assertThat(fakePublisher.telemetryEvents).hasSize(1);
        assertThat(fakePublisher.travelEvents).isEmpty();
        assertThat(fakePublisher.tamperEvents).isEmpty();
    }

    @Test
    @DisplayName("Given subsequent login in another continent within 10 minutes, When recorded, Then impossible travel is detected and event published")
    void testRecordDeviceTelemetry_ImpossibleTravel() {
        // Pre-insert previous login in Tokyo 10 minutes ago
        DeviceIntelligenceEntity prev = new DeviceIntelligenceEntity();
        prev.setDeviceId("dev-tokyo");
        prev.setCustomerId("cust-traveler");
        prev.setIpCountry("JPN");
        prev.setIpCity("Tokyo");
        prev.setIpLatitude(35.6762);
        prev.setIpLongitude(139.6503);
        prev.setCreatedAt(LocalDateTime.now().minusMinutes(10));
        fakeRepo.save(prev);

        // New login in New York (distance ~10,800 km in 10 minutes -> speed > 60,000 km/h)
        DeviceTelemetryRequest newReq = new DeviceTelemetryRequest(
                "dev-nyc", "cust-traveler", "fp-tokyo", "fp-br", null, null, null, "iOS", "Safari", "17", "iPhone", "1170x2532",
                false, false, false, false,
                "208.80.154.224", "USA", "New York", "NY", 40.7128, -74.0060, "ISP", "AS123",
                false, false, false, false, null, null, null, false
        );

        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(newReq);

        assertThat(dto.impossibleTravelDetected()).isTrue();
        assertThat(dto.impossibleTravelSpeedKmh()).isGreaterThan(800.0);
        assertThat(dto.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");
        assertThat(fakePublisher.travelEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given previous login with null coordinates or null createdAt, When recorded, Then handled safely")
    void testRecordDeviceTelemetry_NullCoordinatesInPrevious() {
        // Null coordinates in previous
        DeviceIntelligenceEntity prevNullCoords = new DeviceIntelligenceEntity();
        prevNullCoords.setDeviceId("dev-null-coords");
        prevNullCoords.setCustomerId("cust-null-coords");
        prevNullCoords.setIpLatitude(null);
        prevNullCoords.setIpLongitude(null);
        fakeRepo.save(prevNullCoords);

        DeviceTelemetryRequest req = new DeviceTelemetryRequest(
                "dev-null-coords", "cust-null-coords", "fp-1", "br-1", "macOS", false, false, false, false, false
        );
        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(req);
        assertThat(dto.impossibleTravelDetected()).isFalse();

        // One coordinate null in previous (lat not null, lon null)
        DeviceIntelligenceEntity prevLatOnly = new DeviceIntelligenceEntity();
        prevLatOnly.setDeviceId("dev-lat-only");
        prevLatOnly.setCustomerId("cust-lat-only");
        prevLatOnly.setIpLatitude(40.7128);
        prevLatOnly.setIpLongitude(null);
        fakeRepo.save(prevLatOnly);

        DeviceTelemetryRequest reqLatOnly = new DeviceTelemetryRequest(
                "dev-lat-only-req", "cust-lat-only", "fp-lo", "br-lo", null, null, null, "Windows", "Chrome", "1", "PC", "1080p",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", 40.7128, -74.0060, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceIntelligenceDto dtoLatOnly = deviceService.recordDeviceTelemetry(reqLatOnly);
        assertThat(dtoLatOnly.impossibleTravelDetected()).isFalse();

        // Null createdAt in previous
        fakeRepo.autoSetDates = false;
        DeviceIntelligenceEntity prevNullDate = new DeviceIntelligenceEntity();
        prevNullDate.setDeviceId("dev-null-date");
        prevNullDate.setCustomerId("cust-null-date");
        prevNullDate.setIpLatitude(40.7128);
        prevNullDate.setIpLongitude(-74.0060);
        prevNullDate.setCreatedAt(null);
        fakeRepo.save(prevNullDate);
        fakeRepo.autoSetDates = true;

        DeviceTelemetryRequest req2 = new DeviceTelemetryRequest(
                "dev-null-date-2", "cust-null-date", "fp-2", "br-2", null, null, null, "Android", "Chrome", "1", "Pixel", "1080x1920",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", 40.7128, -74.0060, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceIntelligenceDto dto2 = deviceService.recordDeviceTelemetry(req2);
        assertThat(dto2.impossibleTravelDetected()).isFalse();
    }

    @Test
    @DisplayName("Given device tampering (root, emulator, hooking), When recorded, Then tampering event is published and BLOCK recommended")
    void testRecordDeviceTelemetry_Tampering() {
        DeviceTelemetryRequest req = new DeviceTelemetryRequest(
                "dev-tamper", "cust-hacker", "fp-hw", "fp-br", null, null, null, "Android", "Chrome", "1", "Emulator", "1080x1920",
                true, true, true, true,
                "1.1.1.1", "USA", "NYC", "NY", 40.7128, -74.0060, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );

        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(req);

        assertThat(dto.isEmulator()).isTrue();
        assertThat(dto.isRootedOrJailbroken()).isTrue();
        assertThat(dto.isDebuggerAttached()).isTrue();
        assertThat(dto.isHookingDetected()).isTrue();
        assertThat(dto.recommendation()).isEqualTo("BLOCK");
        assertThat(fakePublisher.tamperEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given multi-accounting device fingerprint, When recorded, Then multi-accounting is flagged")
    void testRecordDeviceTelemetry_MultiAccounting() {
        // Pre-insert 3 devices with fp-syndicate from 3 different customers
        for (int i = 1; i <= 3; i++) {
            DeviceIntelligenceEntity e = new DeviceIntelligenceEntity();
            e.setDeviceId("d-shared-" + i);
            e.setCustomerId("cust-shared-" + i);
            e.setDeviceFingerprint("fp-syndicate");
            fakeRepo.save(e);
        }

        // 4th customer on same device
        DeviceTelemetryRequest req = new DeviceTelemetryRequest(
                "d-shared-4", "cust-shared-4", "fp-syndicate", "br-shared", "Windows",
                false, false, false, false, false
        );

        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(req);

        assertThat(dto.multiAccountingRisk()).isTrue();
        assertThat(dto.associatedCustomerCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("Given null or blank device fingerprint, When recorded, Then associatedCustomerCount is 1")
    void testRecordDeviceTelemetry_NullOrBlankFingerprint() {
        DeviceTelemetryRequest reqNullFp = new DeviceTelemetryRequest(
                "d-null-fp", "cust-x", null, "br-1", "Windows", false, false, false, false, false
        );
        DeviceIntelligenceDto dtoNull = deviceService.recordDeviceTelemetry(reqNullFp);
        assertThat(dtoNull.associatedCustomerCount()).isEqualTo(1);

        DeviceTelemetryRequest reqBlankFp = new DeviceTelemetryRequest(
                "d-blank-fp", "cust-y", "   ", "br-1", "Windows", false, false, false, false, false
        );
        DeviceIntelligenceDto dtoBlank = deviceService.recordDeviceTelemetry(reqBlankFp);
        assertThat(dtoBlank.associatedCustomerCount()).isEqualTo(1);
    }
}
