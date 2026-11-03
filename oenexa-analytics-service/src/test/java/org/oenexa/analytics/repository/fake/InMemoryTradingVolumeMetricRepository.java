package org.oenexa.analytics.repository.fake;

import org.oenexa.analytics.entity.TradingVolumeMetricEntity;
import org.oenexa.analytics.repository.TradingVolumeMetricRepository;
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

public class InMemoryTradingVolumeMetricRepository implements TradingVolumeMetricRepository {

    private final Map<Long, TradingVolumeMetricEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends TradingVolumeMetricEntity> S save(S entity) {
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
    public Optional<TradingVolumeMetricEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<TradingVolumeMetricEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<TradingVolumeMetricEntity> findAllById(Iterable<Long> ids) {
        List<TradingVolumeMetricEntity> list = new ArrayList<>();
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
    public void delete(TradingVolumeMetricEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends TradingVolumeMetricEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<TradingVolumeMetricEntity> findBySymbol(String symbol) {
        return store.values().stream()
                .filter(e -> Objects.equals(symbol, e.getSymbol()))
                .findFirst();
    }

    @Override
    public List<TradingVolumeMetricEntity> findAllByOrderByVolume24hDesc() {
        return store.values().stream()
                .sorted(Comparator.comparing(TradingVolumeMetricEntity::getVolume24h).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends TradingVolumeMetricEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends TradingVolumeMetricEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<TradingVolumeMetricEntity> entities) {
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
    public TradingVolumeMetricEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public TradingVolumeMetricEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public TradingVolumeMetricEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends TradingVolumeMetricEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<TradingVolumeMetricEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<TradingVolumeMetricEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends TradingVolumeMetricEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
