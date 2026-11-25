package org.oenexa.banking.repository.fake;

import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.repository.TransferRepository;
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
 * Thread-safe in-memory fake repository for TransferEntity unit tests.
 */
public class InMemoryTransferRepository implements TransferRepository {

    private final Map<Long, TransferEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(1);

    @Override
    public <S extends TransferEntity> S save(S entity) {
        if (entity.getId() == null) {
            entity.setId(seq.getAndIncrement());
        }
        store.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public Optional<TransferEntity> findByReference(String reference) {
        return store.values().stream()
                .filter(t -> Objects.equals(reference, t.getReference()))
                .findFirst();
    }

    @Override
    public List<TransferEntity> findByUserId(Long userId) {
        return store.values().stream()
                .filter(t -> Objects.equals(userId, t.getUserId()))
                .toList();
    }

    @Override public Optional<TransferEntity> findById(Long id) { return Optional.ofNullable(store.get(id)); }
    @Override public boolean existsById(Long id) { return store.containsKey(id); }
    @Override public List<TransferEntity> findAll() { return new ArrayList<>(store.values()); }
    @Override public List<TransferEntity> findAllById(Iterable<Long> ids) { return List.of(); }
    @Override public long count() { return store.size(); }
    @Override public void deleteById(Long id) { store.remove(id); }
    @Override public void delete(TransferEntity entity) { store.remove(entity.getId()); }
    @Override public void deleteAllById(Iterable<? extends Long> ids) {}
    @Override public void deleteAll(Iterable<? extends TransferEntity> entities) {}
    @Override public void deleteAll() { store.clear(); }
    @Override public void flush() {}
    @Override public <S extends TransferEntity> S saveAndFlush(S entity) { return save(entity); }
    @Override public <S extends TransferEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
    @Override public void deleteAllInBatch(Iterable<TransferEntity> entities) {}
    @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
    @Override public void deleteAllInBatch() {}
    @Override public TransferEntity getOne(Long id) { return store.get(id); }
    @Override public TransferEntity getById(Long id) { return store.get(id); }
    @Override public TransferEntity getReferenceById(Long id) { return store.get(id); }
    @Override public <S extends TransferEntity> Optional<S> findOne(Example<S> e) { return Optional.empty(); }
    @Override public <S extends TransferEntity> List<S> findAll(Example<S> e) { return List.of(); }
    @Override public <S extends TransferEntity> List<S> findAll(Example<S> e, Sort s) { return List.of(); }
    @Override public <S extends TransferEntity> Page<S> findAll(Example<S> e, Pageable p) { return null; }
    @Override public <S extends TransferEntity> long count(Example<S> e) { return 0; }
    @Override public <S extends TransferEntity> boolean exists(Example<S> e) { return false; }
    @Override public <S extends TransferEntity, R> R findBy(Example<S> e, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
    @Override public <S extends TransferEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
    @Override public List<TransferEntity> findAll(Sort sort) { return List.of(); }
    @Override public Page<TransferEntity> findAll(Pageable pageable) { return null; }
}
