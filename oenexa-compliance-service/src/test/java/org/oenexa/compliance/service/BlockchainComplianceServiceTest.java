package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.ComplianceAction;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.kafka.BlockchainComplianceEventPublisher;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.service.impl.BlockchainComplianceServiceImpl;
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

import static org.assertj.core.api.Assertions.assertThat;

class BlockchainComplianceServiceTest {

    private BlockchainComplianceServiceImpl service;
    private FakeBlockchainScreeningRepository fakeRepo;
    private FakeBlockchainComplianceEventPublisher fakePublisher;
    private BlockchainRiskEngine riskEngine;
    private TravelRuleEngine travelRuleEngine;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeBlockchainScreeningRepository();
        fakePublisher = new FakeBlockchainComplianceEventPublisher();
        riskEngine = new BlockchainRiskEngine();
        travelRuleEngine = new TravelRuleEngine();
        service = new BlockchainComplianceServiceImpl(fakeRepo, riskEngine, travelRuleEngine, fakePublisher);
    }

    @Test
    @DisplayName("Given new wallet address, When screenWallet called, Then entity is saved and event published")
    void testScreenWallet_New() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x1111222233334444555566667777888899990000",
                "ETH",
                false, false, false
        );

        BlockchainScreeningResponse resp = service.screenWallet(req);

        assertThat(resp.walletAddress()).isEqualTo(req.walletAddress());
        assertThat(resp.riskScore()).isEqualTo(5);
        assertThat(resp.riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(resp.action()).isEqualTo(ComplianceAction.ALLOW);
        assertThat(resp.blocked()).isFalse();
        assertThat(fakePublisher.screenedEvents).hasSize(1);
        assertThat(fakePublisher.sanctionEvents).isEmpty();
        assertThat(fakeRepo.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Given existing wallet address, When screenWallet called, Then existing record is updated")
    void testScreenWallet_UpdateExisting() {
        BlockchainScreeningEntity existing = new BlockchainScreeningEntity();
        existing.setScreeningId("CHAIN-PREV1");
        existing.setWalletAddress("0x2222333344445555666677778888999900001111");
        existing.setNetwork("ETH");
        existing.setRiskScore(5);
        fakeRepo.save(existing);

        BlockchainScreeningRequest updateReq = new BlockchainScreeningRequest(
                "0x2222333344445555666677778888999900001111",
                "ETH",
                true, false, false
        );

        BlockchainScreeningResponse resp = service.screenWallet(updateReq);

        assertThat(resp.screeningId()).isEqualTo("CHAIN-PREV1");
        assertThat(resp.riskScore()).isEqualTo(95);
        assertThat(resp.hasMixerExposure()).isTrue();
        assertThat(resp.action()).isEqualTo(ComplianceAction.FREEZE_DEPOSIT);
        assertThat(fakeRepo.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Given sanctioned wallet, When screenWallet called, Then sanction event is also published")
    void testScreenWallet_Sanctioned() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c",
                "ETH",
                false, false, true
        );

        BlockchainScreeningResponse resp = service.screenWallet(req);

        assertThat(resp.hasSanctionExposure()).isTrue();
        assertThat(resp.blocked()).isTrue();
        assertThat(resp.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(fakePublisher.sanctionEvents).hasSize(1);
        assertThat(fakePublisher.screenedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given clean on-chain transaction, When evaluateTransaction called, Then ALLOW action and no travel rule")
    void testEvaluateTransaction_Clean() {
        OnChainTransactionEvaluationRequest req = new OnChainTransactionEvaluationRequest(
                "0xtx1", "ETH", "USDT",
                "0x1111000011110000111100001111000011110000",
                "0x2222000022220000222200002222000022220000",
                100.0, 100.0, "c-1"
        );

        OnChainTransactionEvaluationResponse resp = service.evaluateTransaction(req);

        assertThat(resp.action()).isEqualTo(ComplianceAction.ALLOW);
        assertThat(resp.compositeRiskScore()).isEqualTo(5);
        assertThat(resp.requiresTravelRule()).isFalse();
        assertThat(resp.travelRuleTransferId()).isNull();
        assertThat(resp.auditSignature()).isNotNull();
    }

    @Test
    @DisplayName("Given transaction with sanctioned fromAddress, When evaluateTransaction called, Then BLOCK_WITHDRAWAL and reasons populated")
    void testEvaluateTransaction_SanctionedFromAddress() {
        OnChainTransactionEvaluationRequest req = new OnChainTransactionEvaluationRequest(
                "0xtx-from-sanctioned", "ETH", "ETH",
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", // Tornado Cash Router (Sanctioned)
                "0x1111000011110000111100001111000011110000", // Clean toAddress
                5.0, 15000.0, "c-from"
        );

        OnChainTransactionEvaluationResponse resp = service.evaluateTransaction(req);

        assertThat(resp.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(resp.compositeRiskScore()).isEqualTo(100);
        assertThat(resp.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(resp.reasons()).anyMatch(r -> r.contains("Originator address"));
    }

    @Test
    @DisplayName("Given transaction with sanctioned toAddress, When evaluateTransaction called, Then BLOCK_WITHDRAWAL and reasons populated")
    void testEvaluateTransaction_SanctionedToAddress() {
        OnChainTransactionEvaluationRequest req = new OnChainTransactionEvaluationRequest(
                "0xtx2", "ETH", "ETH",
                "0x1111000011110000111100001111000011110000",
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", // Tornado Cash Router
                5.0, 15000.0, "c-1"
        );

        OnChainTransactionEvaluationResponse resp = service.evaluateTransaction(req);

        assertThat(resp.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(resp.compositeRiskScore()).isEqualTo(100);
        assertThat(resp.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(resp.requiresTravelRule()).isTrue();
        assertThat(resp.travelRuleTransferId()).isNotNull();
        assertThat(resp.reasons()).anyMatch(r -> r.contains("Beneficiary address"));
    }

    @Test
    @DisplayName("Given transaction with mixer fromAddress, When evaluateTransaction called, Then FREEZE_DEPOSIT action")
    void testEvaluateTransaction_MixerFromAddress() {
        OnChainTransactionEvaluationRequest req = new OnChainTransactionEvaluationRequest(
                "0xtx3", "ETH", "ETH",
                "0x47ce0c6ed5b0ce3d3a51fdb1c52dc66a7c3c2936", // Tornado Cash 1 ETH
                "0x1111000011110000111100001111000011110000",
                1.0, 3000.0, "c-2"
        );

        OnChainTransactionEvaluationResponse resp = service.evaluateTransaction(req);

        assertThat(resp.action()).isEqualTo(ComplianceAction.FREEZE_DEPOSIT);
        assertThat(resp.reasons()).anyMatch(r -> r.contains("Originator address"));
    }

    @Test
    @DisplayName("Given transaction with high-risk address, When evaluateTransaction called, Then REVIEW action")
    void testEvaluateTransaction_ReviewAction() {
        // High-risk fromAddress
        OnChainTransactionEvaluationRequest reqFrom = new OnChainTransactionEvaluationRequest(
                "0xtx4", "ETH", "USDT",
                "0xdeadbeef1234567890abcdef1234567890abcdef", // High-Risk prefix
                "0x1111000011110000111100001111000011110000",
                500.0, 500.0, "c-3"
        );

        OnChainTransactionEvaluationResponse respFrom = service.evaluateTransaction(reqFrom);
        assertThat(respFrom.action()).isEqualTo(ComplianceAction.REVIEW);
        assertThat(respFrom.compositeRiskScore()).isEqualTo(70);

        // High-risk toAddress
        OnChainTransactionEvaluationRequest reqTo = new OnChainTransactionEvaluationRequest(
                "0xtx5", "ETH", "USDT",
                "0x1111000011110000111100001111000011110000",
                "0xdeadbeef1234567890abcdef1234567890abcdef", // High-Risk prefix
                500.0, 500.0, "c-3"
        );
        OnChainTransactionEvaluationResponse respTo = service.evaluateTransaction(reqTo);
        assertThat(respTo.action()).isEqualTo(ComplianceAction.REVIEW);
    }

    @Test
    @DisplayName("Given existing wallet in repo, When getScreeningByWallet called, Then existing record returned")
    void testGetScreeningByWallet_Existing() {
        BlockchainScreeningEntity entity = new BlockchainScreeningEntity();
        entity.setScreeningId("CHAIN-EXISTING");
        entity.setWalletAddress("0xexist");
        entity.setNetwork("ETH");
        entity.setRiskScore(10);
        entity.setCreatedAt(LocalDateTime.now().minusHours(1));
        entity.setUpdatedAt(null); // test null updatedAt fallback
        entity.setAuditSignature(null); // test null auditSignature fallback
        fakeRepo.save(entity);

        BlockchainScreeningResponse resp = service.getScreeningByWallet("0xexist");

        assertThat(resp.screeningId()).isEqualTo("CHAIN-EXISTING");
        assertThat(resp.riskScore()).isEqualTo(10);
        assertThat(resp.auditSignature()).isEqualTo("SIG-DEFAULT");
    }

    @Test
    @DisplayName("Given wallet not in repo, When getScreeningByWallet called, Then auto-screening runs")
    void testGetScreeningByWallet_NotFound() {
        BlockchainScreeningResponse resp = service.getScreeningByWallet("0xnotfound");

        assertThat(resp.walletAddress()).isEqualTo("0xnotfound");
        assertThat(resp.riskScore()).isEqualTo(5);
        assertThat(fakeRepo.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Given computeHmacSignature, When called with valid, blank, null and invalid algorithm, Then handles fallback")
    void testComputeHmacSignature() {
        String sig = service.computeHmacSignature("test-payload");
        assertThat(sig).isNotBlank();

        String blankAlgo = service.computeHmacSignature("test-payload", "   ");
        assertThat(blankAlgo).isNotBlank();

        String nullAlgo = service.computeHmacSignature("test-payload", null);
        assertThat(nullAlgo).isNotBlank();

        String fallback = service.computeHmacSignature("test-payload", "INVALID_ALGO_XYZ");
        assertThat(fallback).startsWith("SIG-CHAIN-FALLBACK-");
    }

    // --- Fake Test Implementations ---

    public static class FakeBlockchainComplianceEventPublisher implements BlockchainComplianceEventPublisher {
        public final List<PlatformEvent> screenedEvents = new ArrayList<>();
        public final List<PlatformEvent> sanctionEvents = new ArrayList<>();
        public final List<PlatformEvent> travelInitiatedEvents = new ArrayList<>();
        public final List<PlatformEvent> travelCompletedEvents = new ArrayList<>();

        @Override
        public void publishWalletScreened(PlatformEvent event) { screenedEvents.add(event); }

        @Override
        public void publishSanctionExposure(PlatformEvent event) { sanctionEvents.add(event); }

        @Override
        public void publishTravelRuleInitiated(PlatformEvent event) { travelInitiatedEvents.add(event); }

        @Override
        public void publishTravelRuleCompleted(PlatformEvent event) { travelCompletedEvents.add(event); }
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

        @Override
        public List<BlockchainScreeningEntity> findAll() { return new ArrayList<>(store.values()); }

        @Override
        public Optional<BlockchainScreeningEntity> findById(Long aLong) { return Optional.ofNullable(store.get(aLong)); }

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
}
