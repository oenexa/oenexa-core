package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceRiskEvaluationDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.dto.ImpossibleTravelResultDto;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.kafka.DeviceEventPublisher;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.service.impl.DeviceIntelligenceServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceIntelligenceServiceTest {

    private FakeDeviceIntelligenceRepository fakeRepo;
    private FakeDeviceEventPublisher fakePublisher;
    private DeviceIntelligenceService deviceService;

    @BeforeEach
    void setUp() {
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
        // Repository count should remain unchanged
        assertThat(fakeRepo.findAll().size()).isEqualTo(initialSize);

        // Evaluate with existing customer in repo that has coordinates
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

        // Evaluate with null coordinates
        DeviceTelemetryRequest reqNullCoords = new DeviceTelemetryRequest(
                "dev-eval-3", "cust-eval-prev", "fp-eval-3", "br-eval-3", null, null, null, "Windows", "Chrome", "1", "PC", "1080p",
                false, false, false, false,
                "1.1.1.1", "USA", "NYC", "NY", null, null, "ISP", "AS1",
                false, false, false, false, null, null, null, false
        );
        DeviceRiskEvaluationDto evalNullCoords = deviceService.evaluateDeviceRisk(reqNullCoords);
        assertThat(evalNullCoords.impossibleTravelDetected()).isFalse();

        // Evaluate with lat not null but lon null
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
    @DisplayName("Given checkImpossibleTravel with null fields in previous entity, When called, Then safe fallbacks are returned")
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

        // Null latitude / longitude
        ImpossibleTravelResultDto resultNullCoords = deviceService.checkImpossibleTravel("cust-nobody", null, null, null);
        assertThat(resultNullCoords.impossibleTravelDetected()).isFalse();

        // Null lon only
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

        // Check against Philadelphia (150 km in 5 hours = 30 km/h)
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

        // Check against London (5570 km in 15 mins = 22280 km/h)
        ImpossibleTravelResultDto result = deviceService.checkImpossibleTravel("cust-flyer", 51.5074, -0.1278, LocalDateTime.now());

        assertThat(result.impossibleTravelDetected()).isTrue();
        assertThat(result.velocityKmh()).isGreaterThan(800.0);
        assertThat(result.riskRating()).isEqualTo("CRITICAL");
        assertThat(result.recommendation()).isEqualTo("STEP_UP_BIOMETRIC");
    }

    @Test
    @DisplayName("Given computeHmacSignature with valid and fallback algorithms, When called, Then handles gracefully")
    void testComputeHmacSignature() {
        DeviceIntelligenceServiceImpl impl = (DeviceIntelligenceServiceImpl) deviceService;

        String hmacSha256 = impl.computeHmacSignature("payload-test", "HmacSHA256");
        assertThat(hmacSha256).isNotEmpty();

        // null algorithm
        String defaultHmac = impl.computeHmacSignature("payload-test", null);
        assertThat(defaultHmac).isEqualTo(hmacSha256);

        // blank algorithm
        String blankHmac = impl.computeHmacSignature("payload-test", "   ");
        assertThat(blankHmac).isEqualTo(hmacSha256);

        // invalid algorithm exception fallback
        String fallback = impl.computeHmacSignature("payload-test", "INVALID_ALGORITHM_XYZ");
        assertThat(fallback).startsWith("SIG-FALLBACK-");
    }

    // Zero-Mock In-Memory Fake Repository
    public static class FakeDeviceIntelligenceRepository implements DeviceIntelligenceRepository {
        private final Map<Long, DeviceIntelligenceEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public List<DeviceIntelligenceEntity> findByCustomerId(String customerId) {
            return storage.values().stream()
                    .filter(d -> customerId.equals(d.getCustomerId()))
                    .toList();
        }

        @Override
        public List<DeviceIntelligenceEntity> findByDeviceId(String deviceId) {
            return storage.values().stream()
                    .filter(d -> deviceId.equals(d.getDeviceId()))
                    .toList();
        }

        @Override
        public List<DeviceIntelligenceEntity> findByDeviceFingerprint(String deviceFingerprint) {
            return storage.values().stream()
                    .filter(d -> deviceFingerprint != null && deviceFingerprint.equals(d.getDeviceFingerprint()))
                    .toList();
        }

        @Override
        public Optional<DeviceIntelligenceEntity> findTopByCustomerIdOrderByCreatedAtDesc(String customerId) {
            return storage.values().stream()
                    .filter(d -> customerId.equals(d.getCustomerId()))
                    .max(Comparator.comparing(e -> e.getCreatedAt() != null ? e.getCreatedAt() : LocalDateTime.MIN));
        }

        @Override
        public Optional<DeviceIntelligenceEntity> findTopByCustomerIdAndIdNotOrderByCreatedAtDesc(String customerId, Long id) {
            return storage.values().stream()
                    .filter(d -> customerId.equals(d.getCustomerId()) && !id.equals(d.getId()))
                    .max(Comparator.comparing(e -> e.getCreatedAt() != null ? e.getCreatedAt() : LocalDateTime.MIN));
        }

        @Override
        public <S extends DeviceIntelligenceEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            if (autoSetDates && entity.getUpdatedAt() == null) {
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getId(), entity);
            return entity;
        }

        @Override public Optional<DeviceIntelligenceEntity> findById(Long id) { return Optional.ofNullable(storage.get(id)); }
        @Override public boolean existsById(Long id) { return storage.containsKey(id); }
        @Override public List<DeviceIntelligenceEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<DeviceIntelligenceEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) { storage.remove(id); }
        @Override public void delete(DeviceIntelligenceEntity entity) { storage.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends DeviceIntelligenceEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends DeviceIntelligenceEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends DeviceIntelligenceEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<DeviceIntelligenceEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public DeviceIntelligenceEntity getOne(Long id) { return null; }
        @Override public DeviceIntelligenceEntity getById(Long id) { return null; }
        @Override public DeviceIntelligenceEntity getReferenceById(Long id) { return null; }
        @Override public <S extends DeviceIntelligenceEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends DeviceIntelligenceEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends DeviceIntelligenceEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends DeviceIntelligenceEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends DeviceIntelligenceEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends DeviceIntelligenceEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends DeviceIntelligenceEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends DeviceIntelligenceEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<DeviceIntelligenceEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<DeviceIntelligenceEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    // Zero-Mock Fake Event Publisher
    static class FakeDeviceEventPublisher implements DeviceEventPublisher {
        final List<PlatformEvent> telemetryEvents = new ArrayList<>();
        final List<PlatformEvent> travelEvents = new ArrayList<>();
        final List<PlatformEvent> tamperEvents = new ArrayList<>();

        @Override
        public void publishTelemetryRecorded(PlatformEvent event) {
            telemetryEvents.add(event);
        }

        @Override
        public void publishImpossibleTravel(PlatformEvent event) {
            travelEvents.add(event);
        }

        @Override
        public void publishTamperingDetected(PlatformEvent event) {
            tamperEvents.add(event);
        }
    }
}
