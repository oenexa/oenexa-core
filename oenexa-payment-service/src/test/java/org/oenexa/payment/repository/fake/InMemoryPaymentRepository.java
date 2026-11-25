package org.oenexa.payment.repository.fake;

import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.repository.PaymentRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Zero-Mock thread-safe in-memory fake repository for payment tests.
 */
public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<Long, PaymentEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(1);

    @Override
    public <S extends PaymentEntity> S save(S entity) {
        if (entity.getId() == null) {
            entity.setId(seq.getAndIncrement());
        }
        store.put(entity.getId(), entity);
        return entity;
    }

    @Override
    public Optional<PaymentEntity> findByUuid(String uuid) {
        return store.values().stream().filter(p -> uuid.equals(p.getUuid())).findFirst();
    }

    @Override
    public List<PaymentEntity> findByUserIdOrderByCreatedAtDesc(Long userId) {
        return store.values().stream()
                .filter(p -> userId.equals(p.getUserId()))
                .sorted(Comparator.comparing(PaymentEntity::getId).reversed())
                .toList();
    }

    @Override
    public Optional<PaymentEntity> findByProviderReference(String providerReference) {
        return store.values().stream().filter(p -> providerReference.equals(p.getProviderReference())).findFirst();
    }

    @Override public Optional<PaymentEntity> findById(Long id) { return Optional.ofNullable(store.get(id)); }
    @Override public boolean existsById(Long id) { return store.containsKey(id); }
    @Override public List<PaymentEntity> findAll() { return new ArrayList<>(store.values()); }
    @Override public List<PaymentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
    @Override public long count() { return store.size(); }
    @Override public void deleteById(Long id) { store.remove(id); }
    @Override public void delete(PaymentEntity entity) { store.remove(entity.getId()); }
    @Override public void deleteAllById(Iterable<? extends Long> ids) {}
    @Override public void deleteAll(Iterable<? extends PaymentEntity> entities) {}
    @Override public void deleteAll() { store.clear(); }
    @Override public void flush() {}
    @Override public <S extends PaymentEntity> S saveAndFlush(S entity) { return save(entity); }
    @Override public <S extends PaymentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
    @Override public void deleteAllInBatch(Iterable<PaymentEntity> entities) {}
    @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
    @Override public void deleteAllInBatch() {}
    @Override public PaymentEntity getOne(Long id) { return store.get(id); }
    @Override public PaymentEntity getById(Long id) { return store.get(id); }
    @Override public PaymentEntity getReferenceById(Long id) { return store.get(id); }
    @Override public <S extends PaymentEntity> Optional<S> findOne(Example<S> e) { return Optional.empty(); }
    @Override public <S extends PaymentEntity> List<S> findAll(Example<S> e) { return List.of(); }
    @Override public <S extends PaymentEntity> List<S> findAll(Example<S> e, Sort s) { return List.of(); }
    @Override public <S extends PaymentEntity> Page<S> findAll(Example<S> e, Pageable p) { return null; }
    @Override public <S extends PaymentEntity> long count(Example<S> e) { return 0; }
    @Override public <S extends PaymentEntity> boolean exists(Example<S> e) { return false; }
    @Override public <S extends PaymentEntity, R> R findBy(Example<S> e, Function<FluentQuery.FetchableFluentQuery<S>, R> q) { return null; }
    @Override public <S extends PaymentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
    @Override public List<PaymentEntity> findAll(Sort sort) { return List.of(); }
    @Override public Page<PaymentEntity> findAll(Pageable pageable) { return null; }
}
