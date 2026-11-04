package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.DeviceIntelligenceDto;
import org.oenexa.compliance.dto.DeviceTelemetryRequest;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.service.impl.DeviceIntelligenceServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DeviceIntelligenceServiceTest {

    private FakeDeviceIntelligenceRepository fakeRepo;
    private DeviceIntelligenceService deviceService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeDeviceIntelligenceRepository();
        deviceService = new DeviceIntelligenceServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given clean browser telemetry, When recordDeviceTelemetry is called, Then score is 1000")
    void testRecordDeviceTelemetry_Clean() {
        // Given
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-clean", "cust-1", "fp-hw-1", "fp-br-1", "Windows 11", false, false, false, false, false
        );

        // When
        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(request);

        // Then
        assertThat(dto.deviceTrustScore()).isEqualTo(1000);
        assertThat(dto.isEmulator()).isFalse();
    }

    @Test
    @DisplayName("Given emulator and root signals, When recordDeviceTelemetry is called, Then score is penalised by 600")
    void testRecordDeviceTelemetry_EmulatorAndRoot() {
        // Given: 1000 - 300 - 300 = 400
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-rooted", "cust-2", "fp-hw-2", "fp-br-2", "Android 14", true, true, false, false, false
        );

        // When
        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(request);

        // Then
        assertThat(dto.deviceTrustScore()).isEqualTo(400);
        assertThat(dto.isEmulator()).isTrue();
        assertThat(dto.isRootedOrJailbroken()).isTrue();
    }

    @Test
    @DisplayName("Given TOR, proxy, and automation signals, When recordDeviceTelemetry is called, Then score is clamped correctly")
    void testRecordDeviceTelemetry_TorAndAutomation() {
        // Given: 1000 - 250(tor) - 150(proxy) - 200(automation) = 400
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-bot", "cust-3", "fp-hw-3", "fp-br-3", "Linux", false, false, true, true, true
        );

        // When
        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(request);

        // Then
        assertThat(dto.deviceTrustScore()).isEqualTo(400);
        assertThat(dto.isTor()).isTrue();
        assertThat(dto.isAutomation()).isTrue();
    }

    @Test
    @DisplayName("Given customer telemetry history, When getDeviceTelemetryByCustomer is called, Then list is returned")
    void testGetDeviceTelemetryByCustomer() {
        // Given
        DeviceIntelligenceEntity entity = new DeviceIntelligenceEntity();
        entity.setDeviceId("d-1");
        entity.setCustomerId("cust-list");
        entity.setDeviceTrustScore(900);
        fakeRepo.save(entity);

        // When
        List<DeviceIntelligenceDto> list = deviceService.getDeviceTelemetryByCustomer("cust-list");

        // Then
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given telemetry with null createdAt in repository, When mapped to DTO, Then default timestamp is assigned")
    void testRecordDeviceTelemetry_NullCreatedAt() {
        fakeRepo.autoSetDates = false;
        DeviceTelemetryRequest request = new DeviceTelemetryRequest(
                "dev-date-check", "cust-date", "fp-hw", "fp-br", "Android", false, false, false, false, false
        );
        DeviceIntelligenceDto dto = deviceService.recordDeviceTelemetry(request);
        assertThat(dto.recordedAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    static class FakeDeviceIntelligenceRepository implements DeviceIntelligenceRepository {
        private final Map<Long, DeviceIntelligenceEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public List<DeviceIntelligenceEntity> findByCustomerId(String customerId) {
            return storage.values().stream()
                    .filter(d -> customerId.equals(d.getCustomerId()))
                    .toList();
        }

        @Override
        public <S extends DeviceIntelligenceEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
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
}
