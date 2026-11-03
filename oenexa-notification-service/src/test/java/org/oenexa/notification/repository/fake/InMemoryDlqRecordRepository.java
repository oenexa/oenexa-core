package org.oenexa.notification.repository.fake;

import org.oenexa.notification.entity.DlqRecordEntity;
import org.oenexa.notification.repository.DlqRecordRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;

public class InMemoryDlqRecordRepository implements DlqRecordRepository {

    private final Map<Long, DlqRecordEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends DlqRecordEntity> S save(S entity) {
        if (entity.getId() == null) {
            entity.setId(idGen.getAndIncrement());
        }
        if (entity.getUuid() == null) {
            entity.setUuid(UUID.randomUUID().toString());
        }
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(LocalDateTime.now());
        }
        entity.setUpdatedAt(LocalDateTime.now());
        store.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public Optional<DlqRecordEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<DlqRecordEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<DlqRecordEntity> findAllById(Iterable<Long> ids) {
        List<DlqRecordEntity> result = new ArrayList<>();
        for (Long id : ids) {
            if (store.containsKey(id)) {
                result.add(store.get(id));
            }
        }
        return result;
    }

    @Override
    public long count() {
        return store.size();
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }

    @Override
    public void delete(DlqRecordEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends DlqRecordEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<DlqRecordEntity> findByDlqId(String dlqId) {
        return store.values().stream()
                .filter(e -> Objects.equals(dlqId, e.getDlqId()))
                .findFirst();
    }

    @Override
    public List<DlqRecordEntity> findByResolvedFalse() {
        return store.values().stream()
                .filter(e -> Boolean.FALSE.equals(e.getResolved()))
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends DlqRecordEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends DlqRecordEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<DlqRecordEntity> entities) {
        deleteAll(entities);
    }

    @Override
    public void deleteAllByIdInBatch(Iterable<Long> ids) {
        deleteAllById(ids);
    }

    @Override
    public void deleteAllInBatch() {
        deleteAll();
    }

    @Override
    public DlqRecordEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public DlqRecordEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public DlqRecordEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends DlqRecordEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<DlqRecordEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<DlqRecordEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends DlqRecordEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
