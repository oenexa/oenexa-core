package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceEventPublisher;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceIntelligenceRepository;
import org.oenexa.compliance.service.impl.DeviceIntelligenceServiceImpl;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceRiskAndTravelServiceTest {

    private FakeDeviceIntelligenceRepository fakeRepo;
    private FakeDeviceEventPublisher fakePublisher;
    private DeviceIntelligenceServiceImpl deviceService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeRepo = new FakeDeviceIntelligenceRepository();
        fakePublisher = new FakeDeviceEventPublisher();
        deviceService = new DeviceIntelligenceServiceImpl(
                fakeRepo, new HaversineGeoEngine(), new DeviceRiskEngine(), fakePublisher
        );
    }

    @Test
    @DisplayName("Given telemetry request, When evaluateDeviceRisk called, Then risk is evaluated without persisting")
    void testEvaluateDeviceRisk() {
        int initialSize = fakeRepo.findAll().size();

        DeviceTelemetryRequest req = new DeviceTelemetryRequest(
                "dev-eval", "cust-eval", "fp-eval", "br-eval", "macOS", false, false, false, false, false
        );

        DeviceRiskEvaluationDto eval = deviceService.evaluateDeviceRisk(req);

        assertThat(eval.deviceTrustScore()).isEqualTo(1000);
        assertThat(eval.riskRating()).isEqualTo("LOW");
        assertThat(eval.recommendation()).isEqualTo("ALLOW");
        assertThat(eval.auditSignature()).isNotNull();
        assertThat(fakeRepo.findAll().size()).isEqualTo(initialSize);

        DeviceIntelligenceEntity prev = new DeviceIntelligenceEntity();
        prev.setDeviceId("d-prev-eval");
        prev.setCustomerId("cust-eval-prev");
        prev.setIpLatitude(40.7128);
        prev.setIpLongitude(-74.0060);
        prev.setCreatedAt(LocalDateTime.now().minusHours(2));
        fakeRepo.save(prev);

        DeviceTelemetryRequest reqWithPrev = new DeviceTelemetryRequest(
                "dev-eval-2", "cust-eval-prev", "fp-eval-2", "br-eval-2", null, null, null, "Windows", "Chrome", "1", "PC", "1080p",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", 40.7128, -74.0060, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEvaluationDto evalWithPrev = deviceService.evaluateDeviceRisk(reqWithPrev);
        assertThat(evalWithPrev.impossibleTravelDetected()).isFalse();

        DeviceTelemetryRequest reqNullCoords = new DeviceTelemetryRequest(
                "dev-eval-3", "cust-eval-prev", "fp-eval-3", "br-eval-3", null, null, null, "Windows", "Chrome", "1", "PC", "1080p",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", null, null, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEvaluationDto evalNullCoords = deviceService.evaluateDeviceRisk(reqNullCoords);
        assertThat(evalNullCoords.impossibleTravelDetected()).isFalse();

        DeviceTelemetryRequest reqLatOnly = new DeviceTelemetryRequest(
                "dev-eval-4", "cust-eval-prev", "fp-eval-4", "br-eval-4", null, null, null, "Windows", "Chrome", "1", "PC", "1080p",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", 40.7128, null, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEvaluationDto evalLatOnly = deviceService.evaluateDeviceRisk(reqLatOnly);
        assertThat(evalLatOnly.impossibleTravelDetected()).isFalse();
    }

    @Test
    @DisplayName("Given checkImpossibleTravel with null fields in previous entity, When called, Then safe defaults are returned")
    void testCheckImpossibleTravel_NullPreviousFields() {
        fakeRepo.autoSetDates = false;
        DeviceIntelligenceEntity prev = new DeviceIntelligenceEntity();
        prev.setDeviceId("d-null-fields");
        prev.setCustomerId("cust-null-fields");
        prev.setIpCountry(null);
        prev.setIpCity(null);
        prev.setIpLatitude(null);
        prev.setIpLongitude(null);
        prev.setCreatedAt(null);
        fakeRepo.save(prev);
        fakeRepo.autoSetDates = true;

        ImpossibleTravelResultDto result = deviceService.checkImpossibleTravel("cust-null-fields", 40.7128, -74.0060, null);
        assertThat(result.fromCountry()).isEqualTo("UNKNOWN");
        assertThat(result.fromCity()).isEqualTo("UNKNOWN");
    }

    @Test
    @DisplayName("Given entity with null speed and null createdAt, When mapped, Then safe defaults are used")
    void testMapToDto_NullSpeedAndNullCreatedAt() {
        fakeRepo.autoSetDates = false;
        DeviceIntelligenceEntity e = new DeviceIntelligenceEntity();
        e.setDeviceId("d-null-speed");
        e.setCustomerId("c-null");
        e.setImpossibleTravelSpeedKmh(null);
        e.setCreatedAt(null);
        fakeRepo.save(e);
        fakeRepo.autoSetDates = true;

        List<DeviceIntelligenceDto> list = deviceService.getDeviceTelemetryByDeviceId("d-null-speed");
        assertThat(list).hasSize(1);
        assertThat(list.get(0).impossibleTravelSpeedKmh()).isEqualTo(0.0);
        assertThat(list.get(0).recordedAt()).isNotNull();
    }

    @Test
    @DisplayName("Given customer telemetry history, When getDeviceTelemetryByCustomer called, Then list is returned")
    void testGetDeviceTelemetryByCustomer() {
        DeviceIntelligenceEntity e1 = new DeviceIntelligenceEntity();
        e1.setDeviceId("d-1");
        e1.setCustomerId("cust-hist");
        fakeRepo.save(e1);

        DeviceIntelligenceEntity e2 = new DeviceIntelligenceEntity();
        e2.setDeviceId("d-2");
        e2.setCustomerId("cust-hist");
        fakeRepo.save(e2);

        List<DeviceIntelligenceDto> list = deviceService.getDeviceTelemetryByCustomer("cust-hist");
        assertThat(list).hasSize(2);
    }

    @Test
    @DisplayName("Given device ID, When getDeviceTelemetryByDeviceId called, Then list is returned")
    void testGetDeviceTelemetryByDeviceId() {
        DeviceIntelligenceEntity e1 = new DeviceIntelligenceEntity();
        e1.setDeviceId("d-unique");
        e1.setCustomerId("cust-a");
        fakeRepo.save(e1);

        List<DeviceIntelligenceDto> list = deviceService.getDeviceTelemetryByDeviceId("d-unique");
        assertThat(list).hasSize(1);
        assertThat(list.get(0).deviceId()).isEqualTo("d-unique");
    }

    @Test
    @DisplayName("Given checkImpossibleTravel with no history, When called, Then clean default DTO is returned")
    void testCheckImpossibleTravel_NoHistory() {
        ImpossibleTravelResultDto result = deviceService.checkImpossibleTravel("cust-nobody", 40.7128, -74.0060, null);
        assertThat(result.impossibleTravelDetected()).isFalse();
        assertThat(result.velocityKmh()).isEqualTo(0.0);
        assertThat(result.recommendation()).isEqualTo("ALLOW");

        ImpossibleTravelResultDto resultNullCoords = deviceService.checkImpossibleTravel("cust-nobody", null, null, null);
        assertThat(resultNullCoords.impossibleTravelDetected()).isFalse();

        ImpossibleTravelResultDto resultLatOnly = deviceService.checkImpossibleTravel("cust-nobody", 40.7128, null, null);
        assertThat(resultLatOnly.impossibleTravelDetected()).isFalse();
    }

    @Test
    @DisplayName("Given checkImpossibleTravel with history and normal velocity, When called, Then LOW and ALLOW returned")
    void testCheckImpossibleTravel_NormalTravel() {
        DeviceIntelligenceEntity prev = new DeviceIntelligenceEntity();
        prev.setDeviceId("d-prev-normal");
        prev.setCustomerId("cust-walker");
        prev.setIpCountry("USA");
        prev.setIpCity("New York");
        prev.setIpLatitude(40.7128);
        prev.setIpLongitude(-74.0060);
        prev.setCreatedAt(LocalDateTime.now().minusHours(5));
        fakeRepo.save(prev);

        ImpossibleTravelResultDto result = deviceService.checkImpossibleTravel("cust-walker", 39.9526, -75.1652, LocalDateTime.now());
        assertThat(result.impossibleTravelDetected()).isFalse();
        assertThat(result.riskRating()).isEqualTo("LOW");
        assertThat(result.recommendation()).isEqualTo("ALLOW");
    }

    @Test
    @DisplayName("Given checkImpossibleTravel with history and high velocity, When called, Then impossible travel is reported")
    void testCheckImpossibleTravel_WithHistory() {
        DeviceIntelligenceEntity prev = new DeviceIntelligenceEntity();
        prev.setDeviceId("d-prev");
        prev.setCustomerId("cust-flyer");
        prev.setIpCountry("USA");
        prev.setIpCity("New York");
        prev.setIpLatitude(40.7128);
        prev.setIpLongitude(-74.0060);
        prev.setCreatedAt(LocalDateTime.now().minusMinutes(15));
        fakeRepo.save(prev);

        ImpossibleTravelResultDto result = deviceService.checkImpossibleTravel("cust-flyer", 51.5074, -0.1278, LocalDateTime.now());

        assertThat(result.impossibleTravelDetected()).isTrue();
        assertThat(result.velocityKmh()).isGreaterThan(800.0);
        assertThat(result.riskRating()).isEqualTo("CRITICAL");
        assertThat(result.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");
    }

    @Test
    @DisplayName("Given computeHmacSignature with valid and invalid algorithms, When called, Then fails closed on invalid")
    void testComputeHmacSignature() {
        String hmacSha256 = deviceService.computeHmacSignature("payload-test", "HmacSHA256");
        assertThat(hmacSha256).isNotEmpty();

        String defaultHmac = deviceService.computeHmacSignature("payload-test", null);
        assertThat(defaultHmac).isEqualTo(hmacSha256);

        String blankHmac = deviceService.computeHmacSignature("payload-test", "   ");
        assertThat(blankHmac).isEqualTo(hmacSha256);

        assertThatThrownBy(() -> deviceService.computeHmacSignature("payload-test", "INVALID_ALGORITHM_XYZ"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Compliance HMAC signing failed");
    }
}
