package org.oenexa.audit.repository.fake;

import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditLogEntity;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.repository.AuditLogRepository;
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

public class InMemoryAuditLogRepository implements AuditLogRepository {

    private final Map<Long, AuditLogEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends AuditLogEntity> S save(S entity) {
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
    public Optional<AuditLogEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<AuditLogEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<AuditLogEntity> findAllById(Iterable<Long> ids) {
        List<AuditLogEntity> list = new ArrayList<>();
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
    public void delete(AuditLogEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends AuditLogEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<AuditLogEntity> findByUuid(String uuid) {
        return store.values().stream()
                .filter(e -> Objects.equals(uuid, e.getUuid()))
                .findFirst();
    }

    @Override
    public List<AuditLogEntity> findByCorrelationId(String correlationId) {
        return store.values().stream()
                .filter(e -> Objects.equals(correlationId, e.getCorrelationId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogEntity> findByUserId(Long userId) {
        return store.values().stream()
                .filter(e -> Objects.equals(userId, e.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogEntity> findBySeverity(AuditSeverity severity) {
        return store.values().stream()
                .filter(e -> e.getSeverity() == severity)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogEntity> findByEventType(AuditEventType eventType) {
        return store.values().stream()
                .filter(e -> e.getEventType() == eventType)
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends AuditLogEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends AuditLogEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<AuditLogEntity> entities) {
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
    public AuditLogEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public AuditLogEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public AuditLogEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends AuditLogEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<AuditLogEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<AuditLogEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends AuditLogEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
