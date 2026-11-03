package org.oenexa.analytics.repository.fake;

import org.oenexa.analytics.entity.PlatformDailyMetricEntity;
import org.oenexa.analytics.repository.PlatformMetricRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

public class InMemoryPlatformMetricRepository implements PlatformMetricRepository {

    private final Map<Long, PlatformDailyMetricEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends PlatformDailyMetricEntity> S save(S entity) {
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
    public Optional<PlatformDailyMetricEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<PlatformDailyMetricEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<PlatformDailyMetricEntity> findAllById(Iterable<Long> ids) {
        List<PlatformDailyMetricEntity> list = new ArrayList<>();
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
    public void delete(PlatformDailyMetricEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends PlatformDailyMetricEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<PlatformDailyMetricEntity> findTopByOrderByMetricDateDesc() {
        return store.values().stream()
                .max(Comparator.comparing(PlatformDailyMetricEntity::getMetricDate));
    }

    @Override
    public Optional<PlatformDailyMetricEntity> findByMetricDate(LocalDate metricDate) {
        return store.values().stream()
                .filter(e -> Objects.equals(metricDate, e.getMetricDate()))
                .findFirst();
    }

    @Override
    public void flush() {}

    @Override
    public <S extends PlatformDailyMetricEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends PlatformDailyMetricEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<PlatformDailyMetricEntity> entities) {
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
    public PlatformDailyMetricEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public PlatformDailyMetricEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public PlatformDailyMetricEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends PlatformDailyMetricEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<PlatformDailyMetricEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<PlatformDailyMetricEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends PlatformDailyMetricEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
