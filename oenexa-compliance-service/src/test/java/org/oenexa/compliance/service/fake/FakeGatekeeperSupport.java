package org.oenexa.compliance.service.fake;

import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.BlockchainClusterType;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.ComplianceAction;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.GatekeeperEvaluationEntity;
import org.oenexa.compliance.kafka.ComplianceGatekeeperEventPublisher;
import org.oenexa.compliance.repository.GatekeeperEvaluationRepository;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.TrustEngineService;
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
 * Zero-Mock in-memory fakes for ComplianceGatekeeper service tests.
 */
public final class FakeGatekeeperSupport {

    private FakeGatekeeperSupport() {
    }

    public static class FakeTrustEngineService implements TrustEngineService {
        public TrustScoreResponse response;

        @Override public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) { return response; }
        @Override public TrustScoreResponse getTrustProfile(String customerId) {
            return response != null ? response : new TrustScoreResponse(
                    customerId, 500, TrustTier.MEDIUM_RISK, 500, 500, 100, 100, 50, 500, 500, 0, 1000, 30, "SIG-FAKE", LocalDateTime.now()
            );
        }
        @Override public TrustScoreResponse evaluateTrustDynamically(String customerId) { return getTrustProfile(customerId); }
    }

    public static class FakeBlockchainComplianceService implements BlockchainComplianceService {
        public BlockchainScreeningResponse response;

        @Override
        public BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request) {
            return response != null ? response : new BlockchainScreeningResponse(
                    "SCR-FAKE", request.walletAddress(), request.network(), 5,
                    BlockchainRiskCategory.LOW, ComplianceAction.ALLOW, BlockchainClusterType.CLEAN_RETAIL,
                    0.0, 0.0, 0, false, false, false, false, false, "Clean", "None", "SIG-FAKE", LocalDateTime.now()
            );
        }

        @Override
        public OnChainTransactionEvaluationResponse evaluateTransaction(OnChainTransactionEvaluationRequest request) {
            return new OnChainTransactionEvaluationResponse(
                    "TXEVAL-FAKE", request.transactionHash(), request.network(), 10, 10, 10,
                    BlockchainRiskCategory.LOW, ComplianceAction.ALLOW, List.of(), false, null, "SIG-FAKE", LocalDateTime.now()
            );
        }

        @Override public BlockchainScreeningResponse getScreeningByWallet(String walletAddress) { return response; }
    }

    public static class FakeGatekeeperEvaluationRepository implements GatekeeperEvaluationRepository {
        public final Map<String, GatekeeperEvaluationEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override
        public <S extends GatekeeperEvaluationEntity> S save(S entity) {
            if (entity.getId() == null) entity.setId(seq.getAndIncrement());
            if (autoSetDates && entity.getCreatedAt() == null) entity.setCreatedAt(LocalDateTime.now());
            store.put(entity.getEvaluationId(), entity);
            return entity;
        }

        @Override public Optional<GatekeeperEvaluationEntity> findByEvaluationId(String evaluationId) { return Optional.ofNullable(store.get(evaluationId)); }
        @Override public List<GatekeeperEvaluationEntity> findByCustomerId(String customerId) { return store.values().stream().filter(e -> customerId.equals(e.getCustomerId())).toList(); }
        @Override public List<GatekeeperEvaluationEntity> findByCustomerIdOrderByCreatedAtDesc(String customerId) {
            return store.values().stream()
                    .filter(e -> customerId.equals(e.getCustomerId()))
                    .sorted(Comparator.comparing((GatekeeperEvaluationEntity e) -> e.getCreatedAt() != null ? e.getCreatedAt() : LocalDateTime.MIN).reversed())
                    .toList();
        }

        @Override public Optional<GatekeeperEvaluationEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<GatekeeperEvaluationEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<GatekeeperEvaluationEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(GatekeeperEvaluationEntity entity) { store.remove(entity.getEvaluationId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends GatekeeperEvaluationEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends GatekeeperEvaluationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<GatekeeperEvaluationEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public GatekeeperEvaluationEntity getOne(Long id) { return null; }
        @Override public GatekeeperEvaluationEntity getById(Long id) { return null; }
        @Override public GatekeeperEvaluationEntity getReferenceById(Long id) { return null; }
        @Override public <S extends GatekeeperEvaluationEntity> Optional<S> findOne(Example<S> example) { return Optional.empty(); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> findAll(Example<S> example) { return List.of(); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> findAll(Example<S> example, Sort sort) { return List.of(); }
        @Override public <S extends GatekeeperEvaluationEntity> Page<S> findAll(Example<S> example, Pageable pageable) { return null; }
        @Override public <S extends GatekeeperEvaluationEntity> long count(Example<S> example) { return 0; }
        @Override public <S extends GatekeeperEvaluationEntity> boolean exists(Example<S> example) { return false; }
        @Override public <S extends GatekeeperEvaluationEntity, R> R findBy(Example<S> example, Function<FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<GatekeeperEvaluationEntity> findAll(Sort sort) { return List.of(); }
        @Override public Page<GatekeeperEvaluationEntity> findAll(Pageable pageable) { return null; }
    }

    public static class FakeComplianceGatekeeperEventPublisher implements ComplianceGatekeeperEventPublisher {
        public final List<PlatformEvent> evaluatedEvents = new ArrayList<>();
        public final List<PlatformEvent> permittedEvents = new ArrayList<>();
        public final List<PlatformEvent> deniedEvents = new ArrayList<>();

        @Override public void publishGatekeeperEvaluated(PlatformEvent event) { evaluatedEvents.add(event); }
        @Override public void publishAccessPermitted(PlatformEvent event) { permittedEvents.add(event); }
        @Override public void publishAccessDenied(PlatformEvent event) { deniedEvents.add(event); }
    }
}
