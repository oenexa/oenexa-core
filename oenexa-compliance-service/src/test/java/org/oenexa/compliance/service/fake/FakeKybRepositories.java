package org.oenexa.compliance.service.fake;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.oenexa.compliance.entity.CorporateShareholderEntity;
import org.oenexa.compliance.kafka.KybEventPublisher;
import org.oenexa.compliance.repository.CorporateDocumentRepository;
import org.oenexa.compliance.repository.CorporateKybRepository;
import org.oenexa.compliance.repository.CorporateOfficerRepository;
import org.oenexa.compliance.repository.CorporateShareholderRepository;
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
 * Zero-Mock in-memory fake repositories and event publisher for corporate KYB tests.
 */
public final class FakeKybRepositories {

    private FakeKybRepositories() {
    }

    public static class FakeCorporateKybRepository implements CorporateKybRepository {
        private final Map<String, CorporateKybEntity> storage = new HashMap<>();

        @Override public Optional<CorporateKybEntity> findByBusinessId(String businessId) { return Optional.ofNullable(storage.get(businessId)); }
        @Override public Optional<CorporateKybEntity> findByCompanyRegistrationNumber(String regNo) { return storage.values().stream().filter(e -> regNo.equals(e.getCompanyRegistrationNumber())).findFirst(); }
        @Override public List<CorporateKybEntity> findByJurisdiction(String jurisdiction) { return storage.values().stream().filter(e -> jurisdiction.equals(e.getJurisdiction())).toList(); }

        @Override
        public <S extends CorporateKybEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getBusinessId(), entity);
            return entity;
        }

        @Override public Optional<CorporateKybEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateKybEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateKybEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateKybEntity entity) { storage.remove(entity.getBusinessId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateKybEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateKybEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateKybEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateKybEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateKybEntity getOne(Long id) { return null; }
        @Override public CorporateKybEntity getById(Long id) { return null; }
        @Override public CorporateKybEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateKybEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CorporateKybEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends CorporateKybEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CorporateKybEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CorporateKybEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateKybEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateKybEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<CorporateKybEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeCorporateShareholderRepository implements CorporateShareholderRepository {
        private final Map<String, CorporateShareholderEntity> storage = new HashMap<>();

        @Override public Optional<CorporateShareholderEntity> findByShareholderId(String id) { return Optional.ofNullable(storage.get(id)); }
        @Override public List<CorporateShareholderEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(s -> businessId.equals(s.getBusinessId())).toList(); }
        @Override public List<CorporateShareholderEntity> findByOwnerEntityId(String ownerId) { return storage.values().stream().filter(s -> ownerId.equals(s.getOwnerEntityId())).toList(); }

        @Override
        public <S extends CorporateShareholderEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getShareholderId(), entity);
            return entity;
        }

        @Override public Optional<CorporateShareholderEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateShareholderEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateShareholderEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateShareholderEntity entity) { storage.remove(entity.getShareholderId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateShareholderEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateShareholderEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateShareholderEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateShareholderEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateShareholderEntity getOne(Long id) { return null; }
        @Override public CorporateShareholderEntity getById(Long id) { return null; }
        @Override public CorporateShareholderEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateShareholderEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateShareholderEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CorporateShareholderEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CorporateShareholderEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends CorporateShareholderEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CorporateShareholderEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CorporateShareholderEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateShareholderEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateShareholderEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<CorporateShareholderEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeCorporateOfficerRepository implements CorporateOfficerRepository {
        private final Map<String, CorporateOfficerEntity> storage = new HashMap<>();

        @Override public Optional<CorporateOfficerEntity> findByOfficerId(String officerId) { return Optional.ofNullable(storage.get(officerId)); }
        @Override public List<CorporateOfficerEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(o -> businessId.equals(o.getBusinessId())).toList(); }

        @Override
        public <S extends CorporateOfficerEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getOfficerId(), entity);
            return entity;
        }

        @Override public Optional<CorporateOfficerEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateOfficerEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateOfficerEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateOfficerEntity entity) { storage.remove(entity.getOfficerId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateOfficerEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateOfficerEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateOfficerEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateOfficerEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateOfficerEntity getOne(Long id) { return null; }
        @Override public CorporateOfficerEntity getById(Long id) { return null; }
        @Override public CorporateOfficerEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateOfficerEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateOfficerEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CorporateOfficerEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CorporateOfficerEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends CorporateOfficerEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CorporateOfficerEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CorporateOfficerEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateOfficerEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateOfficerEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<CorporateOfficerEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeCorporateDocumentRepository implements CorporateDocumentRepository {
        private final Map<String, CorporateDocumentEntity> storage = new HashMap<>();

        @Override public Optional<CorporateDocumentEntity> findByDocumentId(String documentId) { return Optional.ofNullable(storage.get(documentId)); }
        @Override public List<CorporateDocumentEntity> findByBusinessId(String businessId) { return storage.values().stream().filter(d -> businessId.equals(d.getBusinessId())).toList(); }

        @Override
        public <S extends CorporateDocumentEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getDocumentId(), entity);
            return entity;
        }

        @Override public Optional<CorporateDocumentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateDocumentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateDocumentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateDocumentEntity entity) { storage.remove(entity.getDocumentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateDocumentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateDocumentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateDocumentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateDocumentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateDocumentEntity getOne(Long id) { return null; }
        @Override public CorporateDocumentEntity getById(Long id) { return null; }
        @Override public CorporateDocumentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateDocumentEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateDocumentEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CorporateDocumentEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CorporateDocumentEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends CorporateDocumentEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CorporateDocumentEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CorporateDocumentEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateDocumentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateDocumentEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<CorporateDocumentEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeKybEventPublisher implements KybEventPublisher {
        public final List<PlatformEvent> verifiedEvents = new ArrayList<>();
        public final List<PlatformEvent> rejectedEvents = new ArrayList<>();
        public final List<PlatformEvent> uboEvents = new ArrayList<>();

        @Override public void publishKybVerified(PlatformEvent event) { verifiedEvents.add(event); }
        @Override public void publishKybRejected(PlatformEvent event) { rejectedEvents.add(event); }
        @Override public void publishUboIdentified(PlatformEvent event) { uboEvents.add(event); }
    }
}
