package org.oenexa.securitysvc.repository.fake;

import org.oenexa.securitysvc.entity.FraudEventEntity;
import org.oenexa.securitysvc.repository.FraudEventRepository;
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

public class InMemoryFraudEventRepository implements FraudEventRepository {

    private final Map<Long, FraudEventEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends FraudEventEntity> S save(S entity) {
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
    public Optional<FraudEventEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<FraudEventEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<FraudEventEntity> findAllById(Iterable<Long> ids) {
        List<FraudEventEntity> list = new ArrayList<>();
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
    public void delete(FraudEventEntity entity) {
        store.remove(entity.getId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        for (Long id : ids) {
            store.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends FraudEventEntity> entities) {
        for (FraudEventEntity entity : entities) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public <S extends FraudEventEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        for (S entity : entities) {
            list.add(save(entity));
        }
        return list;
    }

    @Override
    public void flush() {}

    @Override
    public <S extends FraudEventEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends FraudEventEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<FraudEventEntity> entities) {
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
    public FraudEventEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public FraudEventEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public FraudEventEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends FraudEventEntity> Optional<S> findOne(Example<S> example) {
        return Optional.empty();
    }

    @Override
    public <S extends FraudEventEntity> List<S> findAll(Example<S> example) {
        return List.of();
    }

    @Override
    public <S extends FraudEventEntity> List<S> findAll(Example<S> example, Sort sort) {
        return List.of();
    }

    @Override
    public <S extends FraudEventEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        return Page.empty();
    }

    @Override
    public <S extends FraudEventEntity> long count(Example<S> example) {
        return 0;
    }

    @Override
    public <S extends FraudEventEntity> boolean exists(Example<S> example) {
        return false;
    }

    @Override
    public <S extends FraudEventEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        return null;
    }

    @Override
    public List<FraudEventEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<FraudEventEntity> findAll(Pageable pageable) {
        return Page.empty();
    }
}
