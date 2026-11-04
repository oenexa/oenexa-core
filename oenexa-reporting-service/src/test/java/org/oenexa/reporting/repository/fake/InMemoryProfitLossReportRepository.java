package org.oenexa.reporting.repository.fake;

import org.oenexa.reporting.entity.ProfitLossReportEntity;
import org.oenexa.reporting.entity.ReportPeriod;
import org.oenexa.reporting.repository.ProfitLossReportRepository;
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
import java.util.stream.Collectors;

public class InMemoryProfitLossReportRepository implements ProfitLossReportRepository {

    private final Map<Long, ProfitLossReportEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends ProfitLossReportEntity> S save(S entity) {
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
    public List<ProfitLossReportEntity> findByUserId(String userId) {
        return store.values().stream()
                .filter(r -> userId.equals(r.getUserId()))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<ProfitLossReportEntity> findByUserIdAndPeriodAndStartDate(String userId, ReportPeriod period, LocalDate startDate) {
        return store.values().stream()
                .filter(r -> userId.equals(r.getUserId()) && period == r.getPeriod() && startDate.equals(r.getStartDate()))
                .findFirst();
    }

    @Override
    public Optional<ProfitLossReportEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<ProfitLossReportEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<ProfitLossReportEntity> findAllById(Iterable<Long> ids) {
        List<ProfitLossReportEntity> list = new ArrayList<>();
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
    public void delete(ProfitLossReportEntity entity) {
        store.remove(entity.getId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        for (Long id : ids) {
            store.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends ProfitLossReportEntity> entities) {
        for (ProfitLossReportEntity entity : entities) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public <S extends ProfitLossReportEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        for (S entity : entities) {
            list.add(save(entity));
        }
        return list;
    }

    @Override
    public void flush() {}

    @Override
    public <S extends ProfitLossReportEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends ProfitLossReportEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<ProfitLossReportEntity> entities) {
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
    public ProfitLossReportEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public ProfitLossReportEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public ProfitLossReportEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends ProfitLossReportEntity> Optional<S> findOne(Example<S> example) {
        return Optional.empty();
    }

    @Override
    public <S extends ProfitLossReportEntity> List<S> findAll(Example<S> example) {
        return List.of();
    }

    @Override
    public <S extends ProfitLossReportEntity> List<S> findAll(Example<S> example, Sort sort) {
        return List.of();
    }

    @Override
    public <S extends ProfitLossReportEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        return Page.empty();
    }

    @Override
    public <S extends ProfitLossReportEntity> long count(Example<S> example) {
        return 0;
    }

    @Override
    public <S extends ProfitLossReportEntity> boolean exists(Example<S> example) {
        return false;
    }

    @Override
    public <S extends ProfitLossReportEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        return null;
    }

    @Override
    public List<ProfitLossReportEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<ProfitLossReportEntity> findAll(Pageable pageable) {
        return Page.empty();
    }
}
