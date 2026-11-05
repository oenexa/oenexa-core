package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleProtocol;
import org.oenexa.compliance.dto.TravelRuleStatus;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;
import org.oenexa.compliance.dto.VaspLicensingStatus;
import org.oenexa.compliance.entity.CounterpartyVaspEntity;
import org.oenexa.compliance.entity.TravelRuleTransferEntity;
import org.oenexa.compliance.repository.CounterpartyVaspRepository;
import org.oenexa.compliance.repository.TravelRuleTransferRepository;
import org.oenexa.compliance.service.impl.TravelRuleServiceImpl;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TravelRuleServiceTest {

    private TravelRuleServiceImpl service;
    private FakeTravelRuleTransferRepository transferRepo;
    private FakeCounterpartyVaspRepository vaspRepo;
    private TravelRuleEngine travelRuleEngine;
    private BlockchainComplianceServiceTest.FakeBlockchainComplianceEventPublisher publisher;

    @BeforeEach
    void setUp() {
        transferRepo = new FakeTravelRuleTransferRepository();
        vaspRepo = new FakeCounterpartyVaspRepository();
        travelRuleEngine = new TravelRuleEngine();
        publisher = new BlockchainComplianceServiceTest.FakeBlockchainComplianceEventPublisher();
        service = new TravelRuleServiceImpl(transferRepo, vaspRepo, travelRuleEngine, publisher);
        service.initVaspDirectory();
    }

    @Test
    @DisplayName("Given initVaspDirectory, When executed, Then standard default VASPs are seeded")
    void testInitVaspDirectory() {
        List<CounterpartyVaspDto> vasps = service.listVasps();
        assertThat(vasps).isNotEmpty();
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-COINBASE"));
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-BINANCE"));
        assertThat(vasps).anyMatch(v -> v.vaspId().equals("VASP-GARANTEX"));

        // Running again shouldn't duplicate
        int size = vasps.size();
        service.initVaspDirectory();
        assertThat(service.listVasps()).hasSize(size);
    }

    @Test
    @DisplayName("Given valid transfer request to licensed VASP, When initiateTravelRule called, Then transfer created and VASP_VERIFIED")
    void testInitiateTravelRule_Success() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx1", "ETH", "USDT", 5000.0, 5000.0,
                "c-1", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);

        assertThat(dto.transferId()).startsWith("TR-");
        assertThat(dto.status()).isEqualTo(TravelRuleStatus.VASP_VERIFIED);
        assertThat(dto.originatorVaspName()).containsIgnoringCase("OENEXA");
        assertThat(dto.beneficiaryVaspName()).containsIgnoringCase("Coinbase");
        assertThat(dto.auditSignature()).isNotNull();
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer with null transactionHash and unknown originator VASP, When initiateTravelRule called, Then safe fallbacks used")
    void testInitiateTravelRule_NullTxHashAndUnknownOriginatorVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                null, "ETH", "USDT", 200.0, 200.0,
                "c-x", "Alice", "0xalice", null, null, null, null, "VASP-GHOST",
                "Bob", "0xbob", null, "VASP-COINBASE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);
        assertThat(dto.originatorVaspName()).containsIgnoringCase("Unknown");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer with unknown beneficiary VASP, When initiateTravelRule called, Then status is REJECTED and beneName is UNKNOWN")
    void testInitiateTravelRule_UnknownBeneficiaryVasp() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx-unknown-bene", "ETH", "USDT", 2000.0, 2000.0,
                "c-y", "Alice", "0xalice", null, null, null, null, "VASP-OENEXA",
                "Bob", "0xbob", null, "VASP-UNKNOWN-BENE"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);
        assertThat(dto.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dto.beneficiaryVaspName()).isEqualTo("UNKNOWN");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given transfer to sanctioned VASP, When initiateTravelRule called, Then transfer REJECTED")
    void testInitiateTravelRule_Rejected() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx2", "ETH", "USDT", 10000.0, 10000.0,
                "c-2", "Eve Hacker", "0xeve", "Unknown", "RU", "N/A", "PASSPORT", "VASP-OENEXA",
                "Garantex User", "0xgarantex", "RU", "VASP-GARANTEX"
        );

        TravelRuleTransferDto dto = service.initiateTravelRule(req);

        assertThat(dto.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(dto.rejectionReason()).contains("SANCTIONED");
        assertThat(publisher.travelInitiatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given initiated transfer, When verifyTravelRule called with APPROVE, Then status is COMPLETED")
    void testVerifyTravelRule_Approve() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx3", "ETH", "USDT", 5000.0, 5000.0,
                "c-3", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        TravelRuleVerificationRequest verReq = new TravelRuleVerificationRequest(
                initiated.transferId(), "APPROVE", "Compliance approved"
        );
        TravelRuleTransferDto verified = service.verifyTravelRule(verReq);

        assertThat(verified.status()).isEqualTo(TravelRuleStatus.COMPLETED);
        assertThat(publisher.travelCompletedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given initiated transfer, When verifyTravelRule called with REJECT, Then status is REJECTED")
    void testVerifyTravelRule_Reject() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx4", "ETH", "USDT", 5000.0, 5000.0,
                "c-4", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        // Reject with explicit notes
        TravelRuleVerificationRequest verReq1 = new TravelRuleVerificationRequest(
                initiated.transferId(), "REJECT", "Suspicious KYC profile"
        );
        TravelRuleTransferDto verified1 = service.verifyTravelRule(verReq1);
        assertThat(verified1.status()).isEqualTo(TravelRuleStatus.REJECTED);
        assertThat(verified1.rejectionReason()).isEqualTo("Suspicious KYC profile");

        // Reject with null notes
        TravelRuleVerificationRequest verReq2 = new TravelRuleVerificationRequest(
                initiated.transferId(), "REJECT", null
        );
        TravelRuleTransferDto verified2 = service.verifyTravelRule(verReq2);
        assertThat(verified2.rejectionReason()).isEqualTo("Rejected by compliance officer");
    }

    @Test
    @DisplayName("Given non-existent transferId, When verifyTravelRule called, Then IllegalArgumentException is thrown")
    void testVerifyTravelRule_NotFound() {
        TravelRuleVerificationRequest req = new TravelRuleVerificationRequest("TR-NONEXISTENT", "APPROVE", null);
        assertThatThrownBy(() -> service.verifyTravelRule(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Travel rule transfer not found");
    }

    @Test
    @DisplayName("Given transferId, When getTransfer called, Then details returned or exception if not found")
    void testGetTransfer() {
        TravelRuleInitiateRequest req = new TravelRuleInitiateRequest(
                "0xtx5", "ETH", "USDT", 5000.0, 5000.0,
                "c-5", "Alice Smith", "0xalice", "123 Main St", "US", "P123", "PASSPORT", "VASP-OENEXA",
                "Bob Jones", "0xbob", "US", "VASP-COINBASE"
        );
        TravelRuleTransferDto initiated = service.initiateTravelRule(req);

        TravelRuleTransferDto fetched = service.getTransfer(initiated.transferId());
        assertThat(fetched.transferId()).isEqualTo(initiated.transferId());

        assertThatThrownBy(() -> service.getTransfer("TR-UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Given vaspId, When getVasp called, Then vasp returned or fallback")
    void testGetVasp() {
        CounterpartyVaspDto coinbase = service.getVasp("VASP-COINBASE");
        assertThat(coinbase.name()).isEqualTo("Coinbase");
        assertThat(coinbase.licensingStatus()).isEqualTo(VaspLicensingStatus.LICENSED);

        CounterpartyVaspDto unknown = service.getVasp("VASP-GHOST");
        assertThat(unknown.name()).isEqualTo("Unknown VASP");
        assertThat(unknown.licensingStatus()).isEqualTo(VaspLicensingStatus.UNLICENSED);
    }

    @Test
    @DisplayName("Given new VaspDto, When registerVasp called, Then vasp is saved and retrieved")
    void testRegisterVasp() {
        CounterpartyVaspDto custom = new CounterpartyVaspDto(
                "VASP-CUSTOM", "Custom VASP", "Custom VASP AG", "LEI-CUSTOM-1", "DE",
                null, 85, null, false, "https://api.custom.de"
        );

        CounterpartyVaspDto registered = service.registerVasp(custom);
        assertThat(registered.vaspId()).isEqualTo("VASP-CUSTOM");
        assertThat(registered.licensingStatus()).isEqualTo(VaspLicensingStatus.LICENSED);
        assertThat(registered.travelRuleProtocol()).isEqualTo(TravelRuleProtocol.TRISA);

        // Update
        CounterpartyVaspDto update = new CounterpartyVaspDto(
                "VASP-CUSTOM", "Custom VASP Updated", "Custom VASP AG", "LEI-CUSTOM-1", "DE",
                VaspLicensingStatus.LICENSED, 90, TravelRuleProtocol.TRISA, false, "https://api.custom.de"
        );
        CounterpartyVaspDto updated = service.registerVasp(update);
        assertThat(updated.name()).isEqualTo("Custom VASP Updated");
    }

    @Test
    @DisplayName("Given transfer with null dates in entity, When mapTransferToDto executed, Then safe defaults are used")
    void testMapTransferToDto_NullDates() {
        transferRepo.autoSetDates = false;
        TravelRuleTransferEntity e = new TravelRuleTransferEntity();
        e.setTransferId("TR-NULL-DATES");
        e.setOriginatorCustomerId("c-null");
        e.setOriginatorLegalName("Null Legal");
        e.setOriginatorAccountOrWallet("0xnull");
        e.setOriginatorVaspId("VASP-OENEXA");
        e.setBeneficiaryLegalName("Bene Null");
        e.setBeneficiaryAccountOrWallet("0xbene");
        e.setBeneficiaryVaspId("VASP-COINBASE");
        e.setNetwork("ETH");
        e.setAssetSymbol("ETH");
        e.setAmount(1.0);
        e.setUsdValue(2000.0);
        e.setCreatedAt(null);
        e.setUpdatedAt(null);
        transferRepo.save(e);
        transferRepo.autoSetDates = true;

        TravelRuleTransferDto fetched = service.getTransfer("TR-NULL-DATES");
        assertThat(fetched.createdAt()).isNotNull();
        assertThat(fetched.updatedAt()).isNotNull();
    }

    // --- Fake Test Repositories ---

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
