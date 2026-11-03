package org.oenexa.analytics.repository.fake;

import org.oenexa.analytics.entity.RevenueMetricEntity;
import org.oenexa.analytics.repository.RevenueMetricRepository;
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

public class InMemoryRevenueMetricRepository implements RevenueMetricRepository {

    private final Map<Long, RevenueMetricEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends RevenueMetricEntity> S save(S entity) {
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
    public Optional<RevenueMetricEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<RevenueMetricEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<RevenueMetricEntity> findAllById(Iterable<Long> ids) {
        List<RevenueMetricEntity> list = new ArrayList<>();
        for (Long id : ids) {
            if (store.containsKey(id)) {
                list.add(store.get(id));
            }
        }
        return list;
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
    public void delete(RevenueMetricEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends RevenueMetricEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<RevenueMetricEntity> findByPeriod(String period) {
        return store.values().stream()
                .filter(e -> Objects.equals(period, e.getPeriod()))
                .findFirst();
    }

    @Override
    public Optional<RevenueMetricEntity> findTopByOrderByPeriodDesc() {
        return store.values().stream()
                .max(Comparator.comparing(RevenueMetricEntity::getPeriod));
    }

    @Override
    public void flush() {}

    @Override
    public <S extends RevenueMetricEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends RevenueMetricEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<RevenueMetricEntity> entities) {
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
    public RevenueMetricEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public RevenueMetricEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public RevenueMetricEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends RevenueMetricEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<RevenueMetricEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<RevenueMetricEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends RevenueMetricEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
