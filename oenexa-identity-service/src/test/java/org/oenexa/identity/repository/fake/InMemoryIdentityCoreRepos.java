package org.oenexa.identity.repository.fake;

import org.oenexa.identity.entity.IdentityEntity;
import org.oenexa.identity.entity.IdentityGraphEntity;
import org.oenexa.identity.entity.PersonalProfileEntity;
import org.oenexa.identity.repository.IdentityGraphRepository;
import org.oenexa.identity.repository.IdentityRepository;
import org.oenexa.identity.repository.PersonalProfileRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;

/**
 * Zero-Mock thread-safe in-memory fake repositories for identity core domain unit tests.
 */
public final class InMemoryIdentityCoreRepos {

    private InMemoryIdentityCoreRepos() {
    }

    public static class FakeIdentityRepository implements IdentityRepository {
        private final Map<String, IdentityEntity> storage = new HashMap<>();
        public boolean autoSetDates = true;

        @Override
        public Optional<IdentityEntity> findByIdentityId(String identityId) {
            return Optional.ofNullable(storage.get(identityId));
        }

        @Override
        public List<IdentityEntity> findByCustomerId(String customerId) {
            return storage.values().stream().filter(i -> customerId.equals(i.getCustomerId())).toList();
        }

        @Override
        public Optional<IdentityEntity> findByIdentityNumberAndCountryCode(String identityNumber, String countryCode) {
            return storage.values().stream()
                    .filter(i -> identityNumber.equalsIgnoreCase(i.getIdentityNumber())
                            && countryCode.equalsIgnoreCase(i.getCountryCode()))
                    .findFirst();
        }

        @Override
        public boolean existsByIdentityNumberAndCountryCode(String identityNumber, String countryCode) {
            return findByIdentityNumberAndCountryCode(identityNumber, countryCode).isPresent();
        }

        @Override
        public <S extends IdentityEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getIdentityId(), entity);
            return entity;
        }

        @Override public Optional<IdentityEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<IdentityEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityEntity getOne(Long id) { return null; }
        @Override public IdentityEntity getById(Long id) { return null; }
        @Override public IdentityEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends IdentityEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends IdentityEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends IdentityEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends IdentityEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends IdentityEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends IdentityEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<IdentityEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeIdentityGraphRepository implements IdentityGraphRepository {
        public final List<IdentityGraphEntity> storage = new ArrayList<>();

        @Override
        public List<IdentityGraphEntity> findBySourceCustomerId(String sourceCustomerId) {
            return storage.stream().filter(e -> sourceCustomerId.equals(e.getSourceCustomerId())).toList();
        }

        @Override
        public List<IdentityGraphEntity> findByTargetCustomerId(String targetCustomerId) {
            return storage.stream().filter(e -> targetCustomerId.equals(e.getTargetCustomerId())).toList();
        }

        @Override
        public <S extends IdentityGraphEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            storage.add(entity);
            return entity;
        }

        @Override public Optional<IdentityGraphEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<IdentityGraphEntity> findAll() { return storage; }
        @Override public List<IdentityGraphEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(IdentityGraphEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends IdentityGraphEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends IdentityGraphEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends IdentityGraphEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<IdentityGraphEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public IdentityGraphEntity getOne(Long id) { return null; }
        @Override public IdentityGraphEntity getById(Long id) { return null; }
        @Override public IdentityGraphEntity getReferenceById(Long id) { return null; }
        @Override public <S extends IdentityGraphEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends IdentityGraphEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends IdentityGraphEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends IdentityGraphEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends IdentityGraphEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends IdentityGraphEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends IdentityGraphEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends IdentityGraphEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<IdentityGraphEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<IdentityGraphEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakePersonalProfileRepository implements PersonalProfileRepository {
        private final Map<String, PersonalProfileEntity> storage = new HashMap<>();
        public boolean autoSetDates = true;

        @Override
        public Optional<PersonalProfileEntity> findByCustomerId(String customerId) {
            return Optional.ofNullable(storage.get(customerId));
        }

        @Override
        public Optional<PersonalProfileEntity> findByEmail(String email) {
            return storage.values().stream().filter(p -> email.equalsIgnoreCase(p.getEmail())).findFirst();
        }

        @Override
        public List<PersonalProfileEntity> findByFullLegalNameIgnoreCaseAndDateOfBirth(String fullLegalName, LocalDate dateOfBirth) {
            return storage.values().stream()
                    .filter(p -> fullLegalName.equalsIgnoreCase(p.getFullLegalName()) && dateOfBirth.equals(p.getDateOfBirth()))
                    .toList();
        }

        @Override
        public <S extends PersonalProfileEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId((long) storage.size() + 1);
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getCustomerId(), entity);
            return entity;
        }

        @Override public Optional<PersonalProfileEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<PersonalProfileEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<PersonalProfileEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(PersonalProfileEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends PersonalProfileEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends PersonalProfileEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends PersonalProfileEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<PersonalProfileEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public PersonalProfileEntity getOne(Long id) { return null; }
        @Override public PersonalProfileEntity getById(Long id) { return null; }
        @Override public PersonalProfileEntity getReferenceById(Long id) { return null; }
        @Override public <S extends PersonalProfileEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends PersonalProfileEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends PersonalProfileEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends PersonalProfileEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends PersonalProfileEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends PersonalProfileEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends PersonalProfileEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
        @Override public <S extends PersonalProfileEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<PersonalProfileEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<PersonalProfileEntity> findAll(Pageable pageable) { return null; }
    }
}
