package org.oenexa.reporting.repository.fake;

import org.oenexa.reporting.entity.TaxAccountingMethod;
import org.oenexa.reporting.entity.TaxReportEntity;
import org.oenexa.reporting.repository.TaxReportRepository;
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

public class InMemoryTaxReportRepository implements TaxReportRepository {

    private final Map<Long, TaxReportEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends TaxReportEntity> S save(S entity) {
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
    public List<TaxReportEntity> findByUserId(String userId) {
        return store.values().stream()
                .filter(r -> userId.equals(r.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<TaxReportEntity> findByUserIdAndTaxYearAndAccountingMethod(String userId, Integer taxYear, TaxAccountingMethod accountingMethod) {
        return store.values().stream()
                .filter(r -> userId.equals(r.getUserId()) && taxYear.equals(r.getTaxYear()) && accountingMethod == r.getAccountingMethod())
                .findFirst();
    }

    @Override
    public Optional<TaxReportEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<TaxReportEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<TaxReportEntity> findAllById(Iterable<Long> ids) {
        List<TaxReportEntity> list = new ArrayList<>();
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
    public void delete(TaxReportEntity entity) {
        store.remove(entity.getId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        for (Long id : ids) {
            store.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends TaxReportEntity> entities) {
        for (TaxReportEntity entity : entities) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public <S extends TaxReportEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        for (S entity : entities) {
            list.add(save(entity));
        }
        return list;
    }

    @Override
    public void flush() {}

    @Override
    public <S extends TaxReportEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends TaxReportEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<TaxReportEntity> entities) {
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
    public TaxReportEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public TaxReportEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public TaxReportEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends TaxReportEntity> Optional<S> findOne(Example<S> example) {
        return Optional.empty();
    }

    @Override
    public <S extends TaxReportEntity> List<S> findAll(Example<S> example) {
        return List.of();
    }

    @Override
    public <S extends TaxReportEntity> List<S> findAll(Example<S> example, Sort sort) {
        return List.of();
    }

    @Override
    public <S extends TaxReportEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        return Page.empty();
    }

    @Override
    public <S extends TaxReportEntity> long count(Example<S> example) {
        return 0;
    }

    @Override
    public <S extends TaxReportEntity> boolean exists(Example<S> example) {
        return false;
    }

    @Override
    public <S extends TaxReportEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        return null;
    }

    @Override
    public List<TaxReportEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<TaxReportEntity> findAll(Pageable pageable) {
        return Page.empty();
    }
}
