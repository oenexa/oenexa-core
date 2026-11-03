package org.oenexa.securitysvc.repository.fake;

import org.oenexa.securitysvc.entity.HmacNonceEntity;
import org.oenexa.securitysvc.repository.HmacNonceRepository;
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

public class InMemoryHmacNonceRepository implements HmacNonceRepository {

    private final Map<Long, HmacNonceEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends HmacNonceEntity> S save(S entity) {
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
    public Optional<HmacNonceEntity> findByNonce(String nonce) {
        return store.values().stream()
                .filter(n -> nonce.equals(n.getNonce()))
                .findFirst();
    }

    @Override
    public boolean existsByNonce(String nonce) {
        return store.values().stream()
                .anyMatch(n -> nonce.equals(n.getNonce()));
    }

    @Override
    public Optional<HmacNonceEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<HmacNonceEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<HmacNonceEntity> findAllById(Iterable<Long> ids) {
        List<HmacNonceEntity> list = new ArrayList<>();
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
    public void delete(HmacNonceEntity entity) {
        store.remove(entity.getId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        for (Long id : ids) {
            store.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends HmacNonceEntity> entities) {
        for (HmacNonceEntity entity : entities) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public <S extends HmacNonceEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        for (S entity : entities) {
            list.add(save(entity));
        }
        return list;
    }

    @Override
    public void flush() {}

    @Override
    public <S extends HmacNonceEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends HmacNonceEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<HmacNonceEntity> entities) {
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
    public HmacNonceEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public HmacNonceEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public HmacNonceEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends HmacNonceEntity> Optional<S> findOne(Example<S> example) {
        return Optional.empty();
    }

    @Override
    public <S extends HmacNonceEntity> List<S> findAll(Example<S> example) {
        return List.of();
    }

    @Override
    public <S extends HmacNonceEntity> List<S> findAll(Example<S> example, Sort sort) {
        return List.of();
    }

    @Override
    public <S extends HmacNonceEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        return Page.empty();
    }

    @Override
    public <S extends HmacNonceEntity> long count(Example<S> example) {
        return 0;
    }

    @Override
    public <S extends HmacNonceEntity> boolean exists(Example<S> example) {
        return false;
    }

    @Override
    public <S extends HmacNonceEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        return null;
    }

    @Override
    public List<HmacNonceEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<HmacNonceEntity> findAll(Pageable pageable) {
        return Page.empty();
    }
}
