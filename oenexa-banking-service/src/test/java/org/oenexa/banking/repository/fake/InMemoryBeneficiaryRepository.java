package org.oenexa.banking.repository.fake;

import org.oenexa.banking.entity.BeneficiaryEntity;
import org.oenexa.banking.repository.BeneficiaryRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Thread-safe in-memory fake repository for BeneficiaryEntity unit tests.
 */
public class InMemoryBeneficiaryRepository implements BeneficiaryRepository {

    private final Map<Long, BeneficiaryEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(1);

    @Override
    public <S extends BeneficiaryEntity> S save(S entity) {
        if (entity.getId() == null) {
            entity.setId(seq.getAndIncrement());
        }
        store.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public List<BeneficiaryEntity> findByUserId(Long userId) {
        return store.values().stream()
                .filter(b -> Objects.equals(userId, b.getUserId()))
                .toList();
    }

    @Override public Optional<BeneficiaryEntity> findById(Long id) { return Optional.ofNullable(store.get(id)); }
    @Override public boolean existsById(Long id) { return store.containsKey(id); }
    @Override public List<BeneficiaryEntity> findAll() { return new ArrayList<>(store.values()); }
    @Override public List<BeneficiaryEntity> findAllById(Iterable<Long> ids) { return List.of(); }
    @Override public long count() { return store.size(); }
    @Override public void deleteById(Long id) { store.remove(id); }
    @Override public void delete(BeneficiaryEntity entity) { store.remove(entity.getId()); }
    @Override public void deleteAllById(Iterable<? extends Long> ids) {}
    @Override public void deleteAll(Iterable<? extends BeneficiaryEntity> entities) {}
    @Override public void deleteAll() { store.clear(); }
    @Override public void flush() {}
    @Override public <S extends BeneficiaryEntity> S saveAndFlush(S entity) { return save(entity); }
    @Override public <S extends BeneficiaryEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
    @Override public void deleteAllInBatch(Iterable<BeneficiaryEntity> entities) {}
    @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
    @Override public void deleteAllInBatch() {}
    @Override public BeneficiaryEntity getOne(Long id) { return store.get(id); }
    @Override public BeneficiaryEntity getById(Long id) { return store.get(id); }
    @Override public BeneficiaryEntity getReferenceById(Long id) { return store.get(id); }
    @Override public <S extends BeneficiaryEntity> Optional<S> findOne(Example<S> e) { return Optional.empty(); }
    @Override public <S extends BeneficiaryEntity> List<S> findAll(Example<S> e) { return List.of(); }
    @Override public <S extends BeneficiaryEntity> List<S> findAll(Example<S> e, Sort s) { return List.of(); }
    @Override public <S extends BeneficiaryEntity> Page<S> findAll(Example<S> e, Pageable p) { return null; }
    @Override public <S extends BeneficiaryEntity> long count(Example<S> e) { return 0; }
    @Override public <S extends BeneficiaryEntity> boolean exists(Example<S> e) { return false; }
    @Override public <S extends BeneficiaryEntity, R> R findBy(Example<S> e, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
    @Override public <S extends BeneficiaryEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
    @Override public List<BeneficiaryEntity> findAll(Sort sort) { return List.of(); }
    @Override public Page<BeneficiaryEntity> findAll(Pageable pageable) { return null; }
}
