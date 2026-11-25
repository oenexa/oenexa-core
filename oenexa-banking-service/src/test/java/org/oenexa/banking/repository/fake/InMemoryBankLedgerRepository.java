package org.oenexa.banking.repository.fake;

import org.oenexa.banking.entity.LedgerEntryEntity;
import org.oenexa.banking.repository.BankLedgerRepository;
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
 * Thread-safe in-memory fake repository for banking LedgerEntryEntity unit tests.
 */
public class InMemoryBankLedgerRepository implements BankLedgerRepository {

    private final Map<Long, LedgerEntryEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(1000);

    @Override
    public <S extends LedgerEntryEntity> S save(S entity) {
        if (entity.getId() == null) {
            entity.setId(seq.getAndIncrement());
        }
        store.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public List<LedgerEntryEntity> findByAccountId(Long accountId) {
        return store.values().stream()
                .filter(e -> Objects.equals(accountId, e.getAccountId()))
                .toList();
    }

    @Override public Optional<LedgerEntryEntity> findById(Long id) { return Optional.ofNullable(store.get(id)); }
    @Override public boolean existsById(Long id) { return store.containsKey(id); }
    @Override public List<LedgerEntryEntity> findAll() { return new ArrayList<>(store.values()); }
    @Override public List<LedgerEntryEntity> findAllById(Iterable<Long> ids) { return List.of(); }
    @Override public long count() { return store.size(); }
    @Override public void deleteById(Long id) { store.remove(id); }
    @Override public void delete(LedgerEntryEntity entity) { store.remove(entity.getId()); }
    @Override public void deleteAllById(Iterable<? extends Long> ids) {}
    @Override public void deleteAll(Iterable<? extends LedgerEntryEntity> entities) {}
    @Override public void deleteAll() { store.clear(); }
    @Override public void flush() {}
    @Override public <S extends LedgerEntryEntity> S saveAndFlush(S entity) { return save(entity); }
    @Override public <S extends LedgerEntryEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
    @Override public void deleteAllInBatch(Iterable<LedgerEntryEntity> entities) {}
    @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
    @Override public void deleteAllInBatch() {}
    @Override public LedgerEntryEntity getOne(Long id) { return store.get(id); }
    @Override public LedgerEntryEntity getById(Long id) { return store.get(id); }
    @Override public LedgerEntryEntity getReferenceById(Long id) { return store.get(id); }
    @Override public <S extends LedgerEntryEntity> Optional<S> findOne(Example<S> e) { return Optional.empty(); }
    @Override public <S extends LedgerEntryEntity> List<S> findAll(Example<S> e) { return List.of(); }
    @Override public <S extends LedgerEntryEntity> List<S> findAll(Example<S> e, Sort s) { return List.of(); }
    @Override public <S extends LedgerEntryEntity> Page<S> findAll(Example<S> e, Pageable p) { return null; }
    @Override public <S extends LedgerEntryEntity> long count(Example<S> e) { return 0; }
    @Override public <S extends LedgerEntryEntity> boolean exists(Example<S> e) { return false; }
    @Override public <S extends LedgerEntryEntity, R> R findBy(Example<S> e, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
    @Override public <S extends LedgerEntryEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
    @Override public List<LedgerEntryEntity> findAll(Sort sort) { return List.of(); }
    @Override public Page<LedgerEntryEntity> findAll(Pageable pageable) { return null; }
}
