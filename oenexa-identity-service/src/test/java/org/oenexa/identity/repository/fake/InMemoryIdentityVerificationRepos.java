package org.oenexa.identity.repository.fake;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.identity.entity.AddressEntity;
import org.oenexa.identity.entity.BiometricVerificationEntity;
import org.oenexa.identity.entity.IdentityDocumentEntity;
import org.oenexa.identity.kafka.producer.IdentityEventPublisher;
import org.oenexa.identity.repository.AddressRepository;
import org.oenexa.identity.repository.BiometricVerificationRepository;
import org.oenexa.identity.repository.IdentityDocumentRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

/**
 * Zero-Mock thread-safe in-memory fake repositories for identity address, document, and biometric tests.
 */
public final class InMemoryIdentityVerificationRepos {

    private InMemoryIdentityVerificationRepos() {
    }

    public static class FakeAddressRepository implements AddressRepository {
        private final Map<String, AddressEntity> storage = new HashMap<>();

        @Override
        public Optional<AddressEntity> findByAddressId(String addressId) {
            return Optional.ofNullable(storage.get(addressId));
        }

        @Override
        public List<AddressEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(a -> customerId.equals(a.getCustomerId())).toList();
        }

        @Override
        public <S extends AddressEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getAddressId(), entity);
            return entity;
        }

        @Override public Optional<AddressEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AddressEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AddressEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AddressEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AddressEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AddressEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AddressEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AddressEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AddressEntity getOne(Long id) { return null; }
        @Override public AddressEntity getById(Long id) { return null; }
        @Override public AddressEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AddressEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends AddressEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends AddressEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends AddressEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends AddressEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends AddressEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends AddressEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends AddressEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AddressEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<AddressEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeIdentityDocumentRepository implements IdentityDocumentRepository {
        private final Map<String, IdentityDocumentEntity> storage = new HashMap<>();
        public boolean autoSetDates = true;

        @Override
        public Optional<IdentityDocumentEntity> findByDocumentId(String documentId) {
            return Optional.ofNullable(storage.get(documentId));
        }

        @Override
        public List<IdentityDocumentEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(d -> customerId.equals(d.getCustomerId())).toList();
        }

        @Override
        public List<IdentityDocumentEntity> findByIdentityId(String identityId) {
            return storage.values().stream().filter(d -> identityId.equals(d.getIdentityId())).toList();
        }

        @Override
        public Optional<IdentityDocumentEntity> findByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry) {
            return storage.values().stream()
                    .filter(d -> documentNumber.equalsIgnoreCase(d.getDocumentNumber())
                            && issuingCountry.equalsIgnoreCase(d.getIssuingCountry()))
                    .findFirst();
        }

        @Override
        public boolean existsByDocumentNumberAndIssuingCountry(String documentNumber, String issuingCountry) {
            return findByDocumentNumberAndIssuingCountry(documentNumber, issuingCountry).isPresent();
        }

        @Override
        public <S extends IdentityDocumentEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getDocumentId(), entity);
            return entity;
        }

        @Override public Optional<IdentityDocumentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityDocumentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<IdentityDocumentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityDocumentEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityDocumentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityDocumentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityDocumentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityDocumentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityDocumentEntity getOne(Long id) { return null; }
        @Override public IdentityDocumentEntity getById(Long id) { return null; }
        @Override public IdentityDocumentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityDocumentEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityDocumentEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends IdentityDocumentEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends IdentityDocumentEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends IdentityDocumentEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends IdentityDocumentEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends IdentityDocumentEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends IdentityDocumentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityDocumentEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<IdentityDocumentEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeBiometricVerificationRepository implements BiometricVerificationRepository {
        private final Map<String, BiometricVerificationEntity> storage = new HashMap<>();
        public boolean autoSetDates = true;

        @Override
        public Optional<BiometricVerificationEntity> findByVerificationId(String verificationId) {
            return Optional.ofNullable(storage.get(verificationId));
        }

        @Override
        public List<BiometricVerificationEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(b -> customerId.equals(b.getCustomerId())).toList();
        }

        @Override
        public <S extends BiometricVerificationEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getVerificationId(), entity);
            return entity;
        }

        @Override public Optional<BiometricVerificationEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<BiometricVerificationEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<BiometricVerificationEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(BiometricVerificationEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends BiometricVerificationEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends BiometricVerificationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends BiometricVerificationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<BiometricVerificationEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public BiometricVerificationEntity getOne(Long id) { return null; }
        @Override public BiometricVerificationEntity getById(Long id) { return null; }
        @Override public BiometricVerificationEntity getReferenceById(Long id) { return null; }
        @Override public <S extends BiometricVerificationEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends BiometricVerificationEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends BiometricVerificationEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends BiometricVerificationEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends BiometricVerificationEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends BiometricVerificationEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends BiometricVerificationEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends BiometricVerificationEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<BiometricVerificationEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<BiometricVerificationEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeIdentityEventPublisher implements IdentityEventPublisher {
        public final List<PlatformEvent> publishedEvents = new ArrayList<>();

        @Override
        public void publish(String topic, PlatformEvent event) {
            publishedEvents.add(event);
        }
    }
}
