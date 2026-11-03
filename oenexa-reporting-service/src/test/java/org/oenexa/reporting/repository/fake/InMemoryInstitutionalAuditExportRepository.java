package org.oenexa.reporting.repository.fake;

import org.oenexa.reporting.entity.InstitutionalAuditExportEntity;
import org.oenexa.reporting.repository.InstitutionalAuditExportRepository;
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

public class InMemoryInstitutionalAuditExportRepository implements InstitutionalAuditExportRepository {

    private final Map<Long, InstitutionalAuditExportEntity> store = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(1L);

    @Override
    public <S extends InstitutionalAuditExportEntity> S save(S entity) {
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
    public Optional<InstitutionalAuditExportEntity> findByExportId(String exportId) {
        return store.values().stream()
                .filter(e -> exportId.equals(e.getExportId()))
                .findFirst();
    }

    @Override
    public List<InstitutionalAuditExportEntity> findByInstitutionName(String institutionName) {
        return store.values().stream()
                .filter(e -> institutionName.equals(e.getInstitutionName()))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstitutionalAuditExportEntity> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public boolean existsById(Long id) {
        return store.containsKey(id);
    }

    @Override
    public List<InstitutionalAuditExportEntity> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public List<InstitutionalAuditExportEntity> findAllById(Iterable<Long> ids) {
        List<InstitutionalAuditExportEntity> list = new ArrayList<>();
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
    public void delete(InstitutionalAuditExportEntity entity) {
        store.remove(entity.getId());
    }

    @Override
    public void deleteAllById(Iterable<? extends Long> ids) {
        for (Long id : ids) {
            store.remove(id);
        }
    }

    @Override
    public void deleteAll(Iterable<? extends InstitutionalAuditExportEntity> entities) {
        for (InstitutionalAuditExportEntity entity : entities) {
            store.remove(entity.getId());
        }
    }

    @Override
    public void deleteAll() {
        store.clear();
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> List<S> saveAll(Iterable<S> entities) {
        List<S> list = new ArrayList<>();
        for (S entity : entities) {
            list.add(save(entity));
        }
        return list;
    }

    @Override
    public void flush() {}

    @Override
    public <S extends InstitutionalAuditExportEntity> S saveAndFlush(S entity) {
        return save(entity);
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> List<S> saveAllAndFlush(Iterable<S> entities) {
        return saveAll(entities);
    }

    @Override
    public void deleteAllInBatch(Iterable<InstitutionalAuditExportEntity> entities) {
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
    public InstitutionalAuditExportEntity getOne(Long id) {
        return store.get(id);
    }

    @Override
    public InstitutionalAuditExportEntity getById(Long id) {
        return store.get(id);
    }

    @Override
    public InstitutionalAuditExportEntity getReferenceById(Long id) {
        return store.get(id);
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> Optional<S> findOne(Example<S> example) {
        return Optional.empty();
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> List<S> findAll(Example<S> example) {
        return List.of();
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> List<S> findAll(Example<S> example, Sort sort) {
        return List.of();
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> Page<S> findAll(Example<S> example, Pageable pageable) {
        return Page.empty();
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> long count(Example<S> example) {
        return 0;
    }

    @Override
    public <S extends InstitutionalAuditExportEntity> boolean exists(Example<S> example) {
        return false;
    }

    @Override
    public <S extends InstitutionalAuditExportEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) {
        return null;
    }

    @Override
    public List<InstitutionalAuditExportEntity> findAll(Sort sort) {
        return findAll();
    }

    @Override
    public Page<InstitutionalAuditExportEntity> findAll(Pageable pageable) {
        return Page.empty();
    }
}
