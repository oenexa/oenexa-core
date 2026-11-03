package org.oenexa.audit.repository.fake;

import org.oenexa.audit.entity.ActivityLogEntity;
import org.oenexa.audit.repository.ActivityLogRepository;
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

public class InMemoryActivityLogRepository implements ActivityLogRepository {

    private final Map<Long, ActivityLogEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends ActivityLogEntity> S save(S entity) {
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
    public Optional<ActivityLogEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<ActivityLogEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<ActivityLogEntity> findAllById(Iterable<Long> ids) {
        List<ActivityLogEntity> list = new ArrayList<>();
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
    public void delete(ActivityLogEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends ActivityLogEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<ActivityLogEntity> findByUuid(String uuid) {
        return store.values().stream()
                .filter(e -> Objects.equals(uuid, e.getUuid()))
                .findFirst();
    }

    @Override
    public List<ActivityLogEntity> findByCorrelationId(String correlationId) {
        return store.values().stream()
                .filter(e -> Objects.equals(correlationId, e.getCorrelationId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<ActivityLogEntity> findByUserId(Long userId) {
        return store.values().stream()
                .filter(e -> Objects.equals(userId, e.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends ActivityLogEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends ActivityLogEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<ActivityLogEntity> entities) {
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
    public ActivityLogEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public ActivityLogEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public ActivityLogEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends ActivityLogEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<ActivityLogEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<ActivityLogEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends ActivityLogEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
