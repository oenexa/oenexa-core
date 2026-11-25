package org.oenexa.compliance.service.fake;

import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.CaseTimelineEntryEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.EvidenceAttachmentEntity;
import org.oenexa.compliance.kafka.CaseManagementEventPublisher;
import org.oenexa.compliance.repository.CaseTimelineEntryRepository;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.repository.EvidenceAttachmentRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repositories and publisher for compliance case management tests.
 */
public final class FakeCaseRepositories {

    private FakeCaseRepositories() {
    }

    public static class FakeCaseManagementEventPublisher implements CaseManagementEventPublisher {
        public final List<PlatformEvent> caseCreatedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseStatusChangedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseEscalatedEvents = new ArrayList<>();
        public final List<PlatformEvent> evidenceAttachedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseClosedEvents = new ArrayList<>();

        @Override public void publishCaseCreated(PlatformEvent event) { caseCreatedEvents.add(event); }
        @Override public void publishCaseStatusChanged(PlatformEvent event) { caseStatusChangedEvents.add(event); }
        @Override public void publishCaseEscalated(PlatformEvent event) { caseEscalatedEvents.add(event); }
        @Override public void publishEvidenceAttached(PlatformEvent event) { evidenceAttachedEvents.add(event); }
        @Override public void publishCaseClosed(PlatformEvent event) { caseClosedEvents.add(event); }
    }

    public static class FakeComplianceCaseRepository implements ComplianceCaseRepository {
        private final Map<String, ComplianceCaseEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override public Optional<ComplianceCaseEntity> findByCaseId(String caseId) { return Optional.ofNullable(store.get(caseId)); }
        @Override public List<ComplianceCaseEntity> findByCustomerId(String customerId) { return store.values().stream().filter(c -> customerId.equals(c.getCustomerId())).toList(); }
        @Override public List<ComplianceCaseEntity> findByStatus(ComplianceCaseStatus status) { return store.values().stream().filter(c -> status == c.getStatus()).toList(); }

        @Override
        public <S extends ComplianceCaseEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            store.put(entity.getCaseId(), entity);
            return entity;
        }

        @Override public Optional<ComplianceCaseEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<ComplianceCaseEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<ComplianceCaseEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(ComplianceCaseEntity entity) { store.remove(entity.getCaseId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends ComplianceCaseEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends ComplianceCaseEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends ComplianceCaseEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<ComplianceCaseEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public ComplianceCaseEntity getOne(Long id) { return null; }
        @Override public ComplianceCaseEntity getById(Long id) { return null; }
        @Override public ComplianceCaseEntity getReferenceById(Long id) { return null; }
        @Override public <S extends ComplianceCaseEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends ComplianceCaseEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends ComplianceCaseEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends ComplianceCaseEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends ComplianceCaseEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends ComplianceCaseEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends ComplianceCaseEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends ComplianceCaseEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<ComplianceCaseEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<ComplianceCaseEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeEvidenceAttachmentRepository implements EvidenceAttachmentRepository {
        private final Map<String, EvidenceAttachmentEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override public Optional<EvidenceAttachmentEntity> findByAttachmentId(String attachmentId) { return Optional.ofNullable(store.get(attachmentId)); }
        @Override public List<EvidenceAttachmentEntity> findByCaseId(String caseId) { return store.values().stream().filter(e -> caseId.equals(e.getCaseId())).toList(); }
        @Override public long countByCaseId(String caseId) { return store.values().stream().filter(e -> caseId.equals(e.getCaseId())).count(); }

        @Override
        public <S extends EvidenceAttachmentEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            store.put(entity.getAttachmentId(), entity);
            return entity;
        }

        @Override public Optional<EvidenceAttachmentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<EvidenceAttachmentEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<EvidenceAttachmentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(EvidenceAttachmentEntity entity) { store.remove(entity.getAttachmentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends EvidenceAttachmentEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends EvidenceAttachmentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<EvidenceAttachmentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public EvidenceAttachmentEntity getOne(Long id) { return null; }
        @Override public EvidenceAttachmentEntity getById(Long id) { return null; }
        @Override public EvidenceAttachmentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends EvidenceAttachmentEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends EvidenceAttachmentEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends EvidenceAttachmentEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<EvidenceAttachmentEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<EvidenceAttachmentEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeCaseTimelineEntryRepository implements CaseTimelineEntryRepository {
        private final Map<String, CaseTimelineEntryEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override public Optional<CaseTimelineEntryEntity> findByTimelineId(String timelineId) { return Optional.ofNullable(store.get(timelineId)); }
        @Override public List<CaseTimelineEntryEntity> findByCaseIdOrderByCreatedAtAsc(String caseId) {
            return store.values().stream()
                    .filter(t -> caseId.equals(t.getCaseId()))
                    .sorted(Comparator.comparing(t -> t.getCreatedAt() != null ? t.getCreatedAt() : LocalDateTime.MIN))
                    .toList();
        }
        @Override public long countByCaseId(String caseId) { return store.values().stream().filter(t -> caseId.equals(t.getCaseId())).count(); }

        @Override
        public <S extends CaseTimelineEntryEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            store.put(entity.getTimelineId(), entity);
            return entity;
        }

        @Override public Optional<CaseTimelineEntryEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CaseTimelineEntryEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<CaseTimelineEntryEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CaseTimelineEntryEntity entity) { store.remove(entity.getTimelineId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CaseTimelineEntryEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends CaseTimelineEntryEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CaseTimelineEntryEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CaseTimelineEntryEntity getOne(Long id) { return null; }
        @Override public CaseTimelineEntryEntity getById(Long id) { return null; }
        @Override public CaseTimelineEntryEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CaseTimelineEntryEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CaseTimelineEntryEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CaseTimelineEntryEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CaseTimelineEntryEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<CaseTimelineEntryEntity> findAll(Pageable pageable) { return null; }
    }
}
