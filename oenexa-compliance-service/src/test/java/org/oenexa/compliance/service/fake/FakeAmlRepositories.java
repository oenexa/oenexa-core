package org.oenexa.compliance.service.fake;

import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.AmlRuleConfigurationEntity;
import org.oenexa.compliance.entity.AmlTransactionSnapshotEntity;
import org.oenexa.compliance.entity.SuspiciousActivityReportEntity;
import org.oenexa.compliance.kafka.AmlEventPublisher;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.repository.AmlRuleConfigurationRepository;
import org.oenexa.compliance.repository.AmlTransactionSnapshotRepository;
import org.oenexa.compliance.repository.SuspiciousActivityReportRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repositories and event publisher for AML monitoring tests.
 */
public final class FakeAmlRepositories {

    private FakeAmlRepositories() {
    }

    public static class FakeAmlAlertRepository implements AmlAlertRepository {
        private final Map<String, AmlAlertEntity> storage = new HashMap<>();

        @Override public Optional<AmlAlertEntity> findByAlertId(String alertId) { return Optional.ofNullable(storage.get(alertId)); }
        @Override public List<AmlAlertEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId())).toList(); }
        @Override public List<AmlAlertEntity> findByStatus(String status) { return storage.values().stream().filter(a -> status.equals(a.getStatus())).toList(); }
        @Override public List<AmlAlertEntity> findBySeverity(String severity) { return storage.values().stream().filter(a -> severity.equals(a.getSeverity())).toList(); }
        @Override public List<AmlAlertEntity> findByPatternType(AmlPatternType patternType) { return storage.values().stream().filter(a -> patternType == a.getPatternType()).toList(); }
        @Override public List<AmlAlertEntity> findByCustomerIdAndStatus(String customerId, String status) { return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId()) && status.equals(a.getStatus())).toList(); }

        @Override
        public <S extends AmlAlertEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getAlertId(), entity);
            return entity;
        }

        @Override public Optional<AmlAlertEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlAlertEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlAlertEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlAlertEntity entity) { storage.remove(entity.getAlertId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlAlertEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlAlertEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlAlertEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlAlertEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlAlertEntity getOne(Long id) { return null; }
        @Override public AmlAlertEntity getById(Long id) { return null; }
        @Override public AmlAlertEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlAlertEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends AmlAlertEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends AmlAlertEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends AmlAlertEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends AmlAlertEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlAlertEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlAlertEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<AmlAlertEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeAmlTransactionSnapshotRepository implements AmlTransactionSnapshotRepository {
        private final Map<String, AmlTransactionSnapshotEntity> storage = new HashMap<>();

        @Override public Optional<AmlTransactionSnapshotEntity> findByTransactionId(String transactionId) { return storage.values().stream().filter(s -> transactionId.equals(s.getTransactionId())).findFirst(); }
        @Override public List<AmlTransactionSnapshotEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId())).toList(); }
        @Override public List<AmlTransactionSnapshotEntity> findByCustomerIdAndTransactionTimestampAfter(String customerId, LocalDateTime timestamp) {
            return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId()) && s.getTransactionTimestamp().isAfter(timestamp)).toList();
        }
        @Override public List<AmlTransactionSnapshotEntity> findByCounterpartyId(String counterpartyId) { return storage.values().stream().filter(s -> counterpartyId.equals(s.getCounterpartyId())).toList(); }

        @Override
        public <S extends AmlTransactionSnapshotEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            storage.put(entity.getSnapshotId(), entity);
            return entity;
        }

        @Override public Optional<AmlTransactionSnapshotEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlTransactionSnapshotEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlTransactionSnapshotEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlTransactionSnapshotEntity entity) { storage.remove(entity.getSnapshotId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlTransactionSnapshotEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlTransactionSnapshotEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlTransactionSnapshotEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlTransactionSnapshotEntity getOne(Long id) { return null; }
        @Override public AmlTransactionSnapshotEntity getById(Long id) { return null; }
        @Override public AmlTransactionSnapshotEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends AmlTransactionSnapshotEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends AmlTransactionSnapshotEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends AmlTransactionSnapshotEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlTransactionSnapshotEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlTransactionSnapshotEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<AmlTransactionSnapshotEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeSuspiciousActivityReportRepository implements SuspiciousActivityReportRepository {
        private final Map<String, SuspiciousActivityReportEntity> storage = new HashMap<>();

        @Override public Optional<SuspiciousActivityReportEntity> findBySarId(String sarId) { return Optional.ofNullable(storage.get(sarId)); }
        @Override public Optional<SuspiciousActivityReportEntity> findByAlertId(String alertId) { return storage.values().stream().filter(s -> alertId.equals(s.getAlertId())).findFirst(); }
        @Override public List<SuspiciousActivityReportEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(s -> customerId.equals(s.getCustomerId())).toList(); }
        @Override public List<SuspiciousActivityReportEntity> findByStatus(String status) { return storage.values().stream().filter(s -> status.equals(s.getStatus())).toList(); }

        @Override
        public <S extends SuspiciousActivityReportEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getSarId(), entity);
            return entity;
        }

        @Override public Optional<SuspiciousActivityReportEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<SuspiciousActivityReportEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<SuspiciousActivityReportEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(SuspiciousActivityReportEntity entity) { storage.remove(entity.getSarId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends SuspiciousActivityReportEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends SuspiciousActivityReportEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<SuspiciousActivityReportEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public SuspiciousActivityReportEntity getOne(Long id) { return null; }
        @Override public SuspiciousActivityReportEntity getById(Long id) { return null; }
        @Override public SuspiciousActivityReportEntity getReferenceById(Long id) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends SuspiciousActivityReportEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends SuspiciousActivityReportEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends SuspiciousActivityReportEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends SuspiciousActivityReportEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<SuspiciousActivityReportEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<SuspiciousActivityReportEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeAmlRuleConfigurationRepository implements AmlRuleConfigurationRepository {
        private final Map<String, AmlRuleConfigurationEntity> storage = new HashMap<>();

        @Override public Optional<AmlRuleConfigurationEntity> findByRuleId(String ruleId) { return Optional.ofNullable(storage.get(ruleId)); }
        @Override public List<AmlRuleConfigurationEntity> findByPatternType(AmlPatternType patternType) { return storage.values().stream().filter(r -> patternType == r.getPatternType()).toList(); }
        @Override public List<AmlRuleConfigurationEntity> findByEnabledTrue() { return storage.values().stream().filter(AmlRuleConfigurationEntity::isEnabled).toList(); }

        @Override
        public <S extends AmlRuleConfigurationEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            storage.put(entity.getRuleId(), entity);
            return entity;
        }

        @Override public Optional<AmlRuleConfigurationEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlRuleConfigurationEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlRuleConfigurationEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlRuleConfigurationEntity entity) { storage.remove(entity.getRuleId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlRuleConfigurationEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlRuleConfigurationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlRuleConfigurationEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlRuleConfigurationEntity getOne(Long id) { return null; }
        @Override public AmlRuleConfigurationEntity getById(Long id) { return null; }
        @Override public AmlRuleConfigurationEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends AmlRuleConfigurationEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends AmlRuleConfigurationEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends AmlRuleConfigurationEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlRuleConfigurationEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlRuleConfigurationEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<AmlRuleConfigurationEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeAmlEventPublisher implements AmlEventPublisher {
        public final List<PlatformEvent> publishedAlerts = new ArrayList<>();
        public final List<PlatformEvent> publishedSars = new ArrayList<>();

        @Override public void publishAlertCreated(PlatformEvent event) { publishedAlerts.add(event); }
        @Override public void publishSarFiled(PlatformEvent event) { publishedSars.add(event); }
    }
}
