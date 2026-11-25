package org.oenexa.compliance.service.fake;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.kafka.DeviceEventPublisher;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repository and event publisher for device intelligence tests.
 */
public final class FakeDeviceRepositories {

    private FakeDeviceRepositories() {
    }

    public static class FakeDeviceIntelligenceRepository implements DeviceIntelligenceRepository {
        private final Map<Long, DeviceIntelligenceEntity> storage = new HashMap<>();
        public boolean autoSetDates = true;

        @Override
        public List<DeviceIntelligenceEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(d -> customerId.equals(d.getCustomerId())).toList();
        }

        @Override
        public List<DeviceIntelligenceEntity> findByDeviceId(String deviceId) {
            return storage.values().stream().filter(d -> deviceId.equals(d.getDeviceId())).toList();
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
        @Override public <S extends DeviceIntelligenceEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends DeviceIntelligenceEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends DeviceIntelligenceEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends DeviceIntelligenceEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends DeviceIntelligenceEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends DeviceIntelligenceEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends DeviceIntelligenceEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends DeviceIntelligenceEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<DeviceIntelligenceEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<DeviceIntelligenceEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeDeviceEventPublisher implements DeviceEventPublisher {
        public final List<PlatformEvent> telemetryEvents = new ArrayList<>();
        public final List<PlatformEvent> travelEvents = new ArrayList<>();
        public final List<PlatformEvent> tamperEvents = new ArrayList<>();

        @Override public void publishTelemetryRecorded(PlatformEvent event) { telemetryEvents.add(event); }
        @Override public void publishImpossibleTravel(PlatformEvent event) { travelEvents.add(event); }
        @Override public void publishTamperingDetected(PlatformEvent event) { tamperEvents.add(event); }
    }
}
