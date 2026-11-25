package org.oenexa.compliance.service.fake;

import org.oenexa.compliance.entity.CounterpartyVaspEntity;
import org.oenexa.compliance.entity.TravelRuleTransferEntity;
import org.oenexa.compliance.repository.CounterpartyVaspRepository;
import org.oenexa.compliance.repository.TravelRuleTransferRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repositories for FATF Travel Rule service tests.
 */
public final class FakeTravelRuleRepositories {

    private FakeTravelRuleRepositories() {
    }

    public static class FakeTravelRuleTransferRepository implements TravelRuleTransferRepository {
        private final Map<Long, TravelRuleTransferEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override
        public <S extends TravelRuleTransferEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) {
                    entity.setCreatedAt(LocalDateTime.now());
                }
                entity.setUpdatedAt(LocalDateTime.now());
            }
            store.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<TravelRuleTransferEntity> findByTransferId(String transferId) {
            return store.values().stream()
                    .filter(e -> e.getTransferId().equalsIgnoreCase(transferId))
                    .findFirst();
        }

        @Override
        public Optional<TravelRuleTransferEntity> findByTransactionHash(String transactionHash) {
            return store.values().stream()
                    .filter(e -> e.getTransactionHash() != null && e.getTransactionHash().equalsIgnoreCase(transactionHash))
                    .findFirst();
        }

        @Override
        public List<TravelRuleTransferEntity> findByOriginatorCustomerId(String customerId) {
            return store.values().stream()
                    .filter(e -> e.getOriginatorCustomerId().equalsIgnoreCase(customerId))
                    .toList();
        }

        @Override public List<TravelRuleTransferEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public Optional<TravelRuleTransferEntity> findById(Long aLong) { return Optional.ofNullable(store.get(aLong)); }
        @Override public boolean existsById(Long aLong) { return store.containsKey(aLong); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long aLong) { store.remove(aLong); }
        @Override public void delete(TravelRuleTransferEntity entity) { store.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { longs.forEach(store::remove); }
        @Override public void deleteAll(Iterable<? extends TravelRuleTransferEntity> entities) { entities.forEach(e -> store.remove(e.getId())); }
        @Override public void deleteAll() { store.clear(); }
        @Override public <S extends TravelRuleTransferEntity> List<S> saveAll(Iterable<S> entities) { List<S> l = new ArrayList<>(); entities.forEach(e -> l.add(save(e))); return l; }
        @Override public List<TravelRuleTransferEntity> findAllById(Iterable<Long> longs) { List<TravelRuleTransferEntity> l = new ArrayList<>(); longs.forEach(id -> Optional.ofNullable(store.get(id)).ifPresent(l::add)); return l; }
        @Override public void flush() {}
        @Override public <S extends TravelRuleTransferEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends TravelRuleTransferEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<TravelRuleTransferEntity> entities) { deleteAll(entities); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { deleteAllById(longs); }
        @Override public void deleteAllInBatch() { deleteAll(); }
        @Override public TravelRuleTransferEntity getOne(Long aLong) { return store.get(aLong); }
        @Override public TravelRuleTransferEntity getById(Long aLong) { return store.get(aLong); }
        @Override public TravelRuleTransferEntity getReferenceById(Long aLong) { return store.get(aLong); }
        @Override public <S extends TravelRuleTransferEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends TravelRuleTransferEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends TravelRuleTransferEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends TravelRuleTransferEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends TravelRuleTransferEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends TravelRuleTransferEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends TravelRuleTransferEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<TravelRuleTransferEntity> findAll(Sort sort) { return findAll(); }
        @Override public Page<TravelRuleTransferEntity> findAll(Pageable pageable) { return Page.empty(); }
    }

    public static class FakeCounterpartyVaspRepository implements CounterpartyVaspRepository {
        private final Map<Long, CounterpartyVaspEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override
        public <S extends CounterpartyVaspEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            entity.setUpdatedAt(LocalDateTime.now());
            store.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<CounterpartyVaspEntity> findByVaspId(String vaspId) {
            return store.values().stream()
                    .filter(e -> e.getVaspId().equalsIgnoreCase(vaspId))
                    .findFirst();
        }

        @Override
        public List<CounterpartyVaspEntity> findByJurisdictionCountry(String jurisdictionCountry) {
            return store.values().stream()
                    .filter(e -> e.getJurisdictionCountry().equalsIgnoreCase(jurisdictionCountry))
                    .toList();
        }

        @Override public List<CounterpartyVaspEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public Optional<CounterpartyVaspEntity> findById(Long aLong) { return Optional.ofNullable(store.get(aLong)); }
        @Override public boolean existsById(Long aLong) { return store.containsKey(aLong); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long aLong) { store.remove(aLong); }
        @Override public void delete(CounterpartyVaspEntity entity) { store.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { longs.forEach(store::remove); }
        @Override public void deleteAll(Iterable<? extends CounterpartyVaspEntity> entities) { entities.forEach(e -> store.remove(e.getId())); }
        @Override public void deleteAll() { store.clear(); }
        @Override public <S extends CounterpartyVaspEntity> List<S> saveAll(Iterable<S> entities) { List<S> l = new ArrayList<>(); entities.forEach(e -> l.add(save(e))); return l; }
        @Override public List<CounterpartyVaspEntity> findAllById(Iterable<Long> longs) { List<CounterpartyVaspEntity> l = new ArrayList<>(); longs.forEach(id -> Optional.ofNullable(store.get(id)).ifPresent(l::add)); return l; }
        @Override public void flush() {}
        @Override public <S extends CounterpartyVaspEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CounterpartyVaspEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<CounterpartyVaspEntity> entities) { deleteAll(entities); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { deleteAllById(longs); }
        @Override public void deleteAllInBatch() { deleteAll(); }
        @Override public CounterpartyVaspEntity getOne(Long aLong) { return store.get(aLong); }
        @Override public CounterpartyVaspEntity getById(Long aLong) { return store.get(aLong); }
        @Override public CounterpartyVaspEntity getReferenceById(Long aLong) { return store.get(aLong); }
        @Override public <S extends CounterpartyVaspEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends CounterpartyVaspEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends CounterpartyVaspEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends CounterpartyVaspEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends CounterpartyVaspEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends CounterpartyVaspEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends CounterpartyVaspEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<CounterpartyVaspEntity> findAll(Sort sort) { return findAll(); }
        @Override public Page<CounterpartyVaspEntity> findAll(Pageable pageable) { return Page.empty(); }
    }
}
