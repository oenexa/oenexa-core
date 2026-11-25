package org.oenexa.compliance.service.fake;

import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.kafka.BlockchainComplianceEventPublisher;
import org.oenexa.compliance.kafka.FraudComplianceEventPublisher;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.FluentQuery;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Zero-Mock in-memory fake repositories and publishers for blockchain compliance and fraud tests.
 */
public final class FakeBlockchainAndFraudRepositories {

    private FakeBlockchainAndFraudRepositories() {
    }

    public static class FakeBlockchainComplianceEventPublisher implements BlockchainComplianceEventPublisher {
        public final List<PlatformEvent> screenedEvents = new ArrayList<>();
        public final List<PlatformEvent> sanctionEvents = new ArrayList<>();
        public final List<PlatformEvent> travelInitiatedEvents = new ArrayList<>();
        public final List<PlatformEvent> travelCompletedEvents = new ArrayList<>();

        @Override public void publishWalletScreened(PlatformEvent event) { screenedEvents.add(event); }
        @Override public void publishSanctionExposure(PlatformEvent event) { sanctionEvents.add(event); }
        @Override public void publishTravelRuleInitiated(PlatformEvent event) { travelInitiatedEvents.add(event); }
        @Override public void publishTravelRuleCompleted(PlatformEvent event) { travelCompletedEvents.add(event); }
    }

    public static class FakeBlockchainScreeningRepository implements BlockchainScreeningRepository {
        private final Map<Long, BlockchainScreeningEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override
        public <S extends BlockchainScreeningEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            store.put(entity.getId(), entity);
            return entity;
        }

        @Override
        public Optional<BlockchainScreeningEntity> findByWalletAddressAndNetwork(String walletAddress, String network) {
            return store.values().stream()
                    .filter(e -> e.getWalletAddress().equalsIgnoreCase(walletAddress) && e.getNetwork().equalsIgnoreCase(network))
                    .findFirst();
        }

        @Override
        public Optional<BlockchainScreeningEntity> findTopByWalletAddressOrderByCreatedAtDesc(String walletAddress) {
            return store.values().stream()
                    .filter(e -> e.getWalletAddress().equalsIgnoreCase(walletAddress))
                    .max(Comparator.comparing(BlockchainScreeningEntity::getCreatedAt));
        }

        @Override
        public List<BlockchainScreeningEntity> findByWalletAddress(String walletAddress) {
            return store.values().stream()
                    .filter(e -> e.getWalletAddress().equalsIgnoreCase(walletAddress))
                    .toList();
        }

        @Override public List<BlockchainScreeningEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public Optional<BlockchainScreeningEntity> findById(Long aLong) { return Optional.ofNullable(store.get(aLong)); }
        @Override public boolean existsById(Long aLong) { return store.containsKey(aLong); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long aLong) { store.remove(aLong); }
        @Override public void delete(BlockchainScreeningEntity entity) { store.remove(entity.getId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { longs.forEach(store::remove); }
        @Override public void deleteAll(Iterable<? extends BlockchainScreeningEntity> entities) { entities.forEach(e -> store.remove(e.getId())); }
        @Override public void deleteAll() { store.clear(); }
        @Override public <S extends BlockchainScreeningEntity> List<S> saveAll(Iterable<S> entities) { List<S> l = new ArrayList<>(); entities.forEach(e -> l.add(save(e))); return l; }
        @Override public List<BlockchainScreeningEntity> findAllById(Iterable<Long> longs) { List<BlockchainScreeningEntity> l = new ArrayList<>(); longs.forEach(id -> Optional.ofNullable(store.get(id)).ifPresent(l::add)); return l; }
        @Override public void flush() {}
        @Override public <S extends BlockchainScreeningEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends BlockchainScreeningEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return saveAll(entities); }
        @Override public void deleteAllInBatch(Iterable<BlockchainScreeningEntity> entities) { deleteAll(entities); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { deleteAllById(longs); }
        @Override public void deleteAllInBatch() { deleteAll(); }
        @Override public BlockchainScreeningEntity getOne(Long aLong) { return store.get(aLong); }
        @Override public BlockchainScreeningEntity getById(Long aLong) { return store.get(aLong); }
        @Override public BlockchainScreeningEntity getReferenceById(Long aLong) { return store.get(aLong); }
        @Override public <S extends BlockchainScreeningEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends BlockchainScreeningEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends BlockchainScreeningEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends BlockchainScreeningEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return Page.empty(); }
        @Override public <S extends BlockchainScreeningEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends BlockchainScreeningEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends BlockchainScreeningEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public List<BlockchainScreeningEntity> findAll(Sort sort) { return findAll(); }
        @Override public Page<BlockchainScreeningEntity> findAll(Pageable pageable) { return Page.empty(); }
    }

    public static class FakeFraudComplianceEventPublisher implements FraudComplianceEventPublisher {
        public final List<PlatformEvent> evaluatedEvents = new ArrayList<>();
        public final List<PlatformEvent> highRiskEvents = new ArrayList<>();
        public final List<PlatformEvent> actionTriggeredEvents = new ArrayList<>();

        @Override public void publishFraudEvaluated(PlatformEvent event) { evaluatedEvents.add(event); }
        @Override public void publishHighRiskDetected(PlatformEvent event) { highRiskEvents.add(event); }
        @Override public void publishActionTriggered(PlatformEvent event) { actionTriggeredEvents.add(event); }
    }

    public static class FakeFraudAssessmentRepository implements FraudAssessmentRepository {
        private final Map<String, FraudAssessmentEntity> storage = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override public Optional<FraudAssessmentEntity> findByAssessmentId(String assessmentId) { return Optional.ofNullable(storage.get(assessmentId)); }
        @Override public List<FraudAssessmentEntity> findByCustomerId(String customerId) { return storage.values().stream().filter(f -> customerId.equals(f.getCustomerId())).toList(); }
        @Override public Optional<FraudAssessmentEntity> findByTransactionId(String transactionId) { return storage.values().stream().filter(f -> transactionId.equals(f.getTransactionId())).findFirst(); }

        @Override
        public <S extends FraudAssessmentEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getAssessmentId(), entity);
            return entity;
        }

        @Override public Optional<FraudAssessmentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<FraudAssessmentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<FraudAssessmentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(FraudAssessmentEntity entity) { storage.remove(entity.getAssessmentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends FraudAssessmentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends FraudAssessmentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends FraudAssessmentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<FraudAssessmentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public FraudAssessmentEntity getOne(Long id) { return null; }
        @Override public FraudAssessmentEntity getById(Long id) { return null; }
        @Override public FraudAssessmentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends FraudAssessmentEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends FraudAssessmentEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends FraudAssessmentEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends FraudAssessmentEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends FraudAssessmentEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends FraudAssessmentEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends FraudAssessmentEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends FraudAssessmentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<FraudAssessmentEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<FraudAssessmentEntity> findAll(Pageable pageable) { return null; }
    }
}
