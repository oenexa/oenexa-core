package org.oenexa.compliance.service.fake;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.kafka.TrustEngineEventPublisher;
import org.oenexa.compliance.repository.TrustProfileRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repository and event publisher for trust engine tests.
 */
public final class FakeTrustRepositories {

    private FakeTrustRepositories() {
    }

    public static class FakeTrustProfileRepository implements TrustProfileRepository {
        private final Map<String, TrustProfileEntity> storage = new HashMap<>();

        @Override
        public Optional<TrustProfileEntity> findByCustomerId(String customerId) {
            return Optional.ofNullable(storage.get(customerId));
        }

        @Override
        public <S extends TrustProfileEntity> S save(S entity) {
            storage.put(entity.getCustomerId(), entity);
            return entity;
        }

        @Override public <S extends TrustProfileEntity> List<S> saveAll(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public Optional<TrustProfileEntity> findById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public boolean existsById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public List<TrustProfileEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<TrustProfileEntity> findAllById(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public void delete(TrustProfileEntity entity) { storage.remove(entity.getCustomerId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAll(Iterable<? extends TrustProfileEntity> entities) { storage.clear(); }
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends TrustProfileEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends TrustProfileEntity> List<S> saveAllAndFlush(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch(Iterable<TrustProfileEntity> entities) { storage.clear(); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch() { storage.clear(); }
        @Override public TrustProfileEntity getOne(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public TrustProfileEntity getById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public TrustProfileEntity getReferenceById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> Optional<S> findOne(Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> List<S> findAll(Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> List<S> findAll(Example<S> example, Sort sort) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> Page<S> findAll(Example<S> example, Pageable pageable) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> long count(Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> boolean exists(Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { throw new UnsupportedOperationException(); }
        @Override public List<TrustProfileEntity> findAll(Sort sort) { return findAll(); }
        @Override public Page<TrustProfileEntity> findAll(Pageable pageable) { throw new UnsupportedOperationException(); }
    }

    public static class FakeTrustEngineEventPublisher implements TrustEngineEventPublisher {
        public final List<PlatformEvent> publishedEvents = new ArrayList<>();

        @Override
        public void publishTrustEvaluated(PlatformEvent event) {
            publishedEvents.add(event);
        }
    }
}
