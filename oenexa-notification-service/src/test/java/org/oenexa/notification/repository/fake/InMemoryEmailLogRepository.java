package org.oenexa.notification.repository.fake;

import org.oenexa.notification.entity.EmailLogEntity;
import org.oenexa.notification.repository.EmailLogRepository;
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

public class InMemoryEmailLogRepository implements EmailLogRepository {

    private final Map<Long, EmailLogEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends EmailLogEntity> S save(S entity) {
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
    public Optional<EmailLogEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<EmailLogEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<EmailLogEntity> findAllById(Iterable<Long> ids) {
        List<EmailLogEntity> list = new ArrayList<>();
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
    public void delete(EmailLogEntity entity) {
        if (entity != null && entity.getId() != null) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        ids.forEach(store::remove);
    }

    @Override
    public void deleteAll(Iterable<? extends EmailLogEntity> entities) {
        entities.forEach(this::delete);
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public List<EmailLogEntity> findByRecipientEmail(String recipientEmail) {
        return store.values().stream()
                .filter(e -> Objects.equals(recipientEmail, e.getRecipientEmail()))
                .collect(Collectors.toList());
    }

    @Override
    public List<EmailLogEntity> findByNotificationId(Long notificationId) {
        return store.values().stream()
                .filter(e -> Objects.equals(notificationId, e.getNotificationId()))
                .collect(Collectors.toList());
    }

    @Override
    public void flush() {}

    @Override
    public <S extends EmailLogEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends EmailLogEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public void deleteAllInBatch(Iterable<EmailLogEntity> entities) {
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
    public EmailLogEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public EmailLogEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public EmailLogEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends EmailLogEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        entities.forEach(e -> list.add(save(e)));
        return list;
    }

    @Override
    public List<EmailLogEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<EmailLogEntity> findAll(Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> Optional<S> findOne(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> List<S> findAll(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> List<S> findAll(Example<S> example, Sort sort) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> long count(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity> boolean exists(Example<S> example) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <S extends EmailLogEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        throw new UnsupportedOperationException();
    }
}
