package org.oenexa.notification.repository.fake;

import org.oenexa.notification.entity.NotificationEntity;
import org.oenexa.notification.entity.NotificationStatus;
import org.oenexa.notification.repository.NotificationRepository;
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

public class InMemoryNotificationRepository implements NotificationRepository {

    private final Map<Long, NotificationEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends NotificationEntity> S save(S entity) {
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
    public Optional<NotificationEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<NotificationEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<NotificationEntity> findAllById(Iterable<Long> ids) {
        List<NotificationEntity> result = new ArrayList<>();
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
    public void delete(NotificationEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends NotificationEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public Optional<NotificationEntity> findByUuid(String uuid) {
        return store.values().stream()
                .filter(e -> Objects.equals(uuid, e.getUuid()))
                .findFirst();
    }

    @Override
    public List<NotificationEntity> findByUserId(Long userId) {
        return store.values().stream()
                .filter(e -> Objects.equals(userId, e.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<NotificationEntity> findByStatus(NotificationStatus status) {
        return store.values().stream()
                .filter(e -> e.getStatus() == status)
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends NotificationEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends NotificationEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> result = new ArrayList<>();
        entities.forEach(e -> result.add(save(e)));
        return result;
    }

    @Override
    public void deleteAllInBatch(Iterable<NotificationEntity> entities) {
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
    public NotificationEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public NotificationEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public NotificationEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends NotificationEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> result = new ArrayList<>();
        entities.forEach(e -> result.add(save(e)));
        return result;
    }

    @Override
    public List<NotificationEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<NotificationEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends NotificationEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
