package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.service.impl.BlockchainComplianceServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class BlockchainComplianceServiceTest {

    private FakeBlockchainScreeningRepository fakeRepo;
    private BlockchainComplianceService blockchainService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeBlockchainScreeningRepository();
        blockchainService = new BlockchainComplianceServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given known Tornado Cash sanctioned address, When screenWallet is called, Then CRITICAL category and blocked")
    void testScreenWallet_SanctionedMixer() {
        // Given
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", "ETHEREUM", false, false, false
        );

        // When
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(response.riskScore()).isEqualTo(99);
        assertThat(response.blocked()).isTrue();
    }

    @Test
    @DisplayName("Given mixer exposure flag, When screenWallet is called, Then CRITICAL category and blocked")
    void testScreenWallet_MixerFlag() {
        // Given
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x1111111111111111111111111111111111111111", "ETHEREUM", true, false, false
        );

        // When
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(response.hasMixerExposure()).isTrue();
        assertThat(response.blocked()).isTrue();
    }

    @Test
    @DisplayName("Given clean retail wallet address, When screenWallet is called, Then LOW category and not blocked")
    void testScreenWallet_CleanRetail() {
        // Given
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x742d35cc6634c0532925a3b844bc454e4438f44e", "ETHEREUM", false, false, false
        );

        // When
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(response.riskScore()).isEqualTo(15);
        assertThat(response.blocked()).isFalse();
    }

    @Test
    @DisplayName("Given explicit sanction exposure flag on ordinary address, When screenWallet is called, Then CRITICAL category and blocked")
    void testScreenWallet_ExplicitSanctionFlag() {
        // Given: ordinary address, but sanction exposure flag is true
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x2222222222222222222222222222222222222222", "ETHEREUM", false, false, true
        );

        // When
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(response.hasSanctionExposure()).isTrue();
        assertThat(response.blocked()).isTrue();
        assertThat(response.clusterLabel()).isEqualTo("OFAC_SPECIALLY_DESIGNATED_CLUSTER");
    }

    @Test
    @DisplayName("Given darknet exposure flag, When screenWallet is called, Then CRITICAL category and blocked")
    void testScreenWallet_DarknetFlag() {
        // Given
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x3333333333333333333333333333333333333333", "ETHEREUM", false, true, false
        );

        // When
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(response.hasDarknetExposure()).isTrue();
        assertThat(response.blocked()).isTrue();
        assertThat(response.clusterLabel()).isEqualTo("ILLICIT_DARKNET_MARKET");
    }

    @Test
    @DisplayName("Given existing wallet screening, When screened again, Then existing entity is updated")
    void testScreenWallet_UpdateExisting() {
        // Given: existing record in repository
        BlockchainScreeningEntity entity = new BlockchainScreeningEntity();
        entity.setScreeningId("CHAIN-EXISTING");
        entity.setWalletAddress("0x4444444444444444444444444444444444444444");
        entity.setNetwork("ETHEREUM");
        fakeRepo.save(entity);

        // When
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x4444444444444444444444444444444444444444", "ETHEREUM", false, false, false
        );
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);

        // Then
        assertThat(response.screeningId()).isEqualTo("CHAIN-EXISTING");
        assertThat(response.riskScore()).isEqualTo(15);
    }

    @Test
    @DisplayName("Given entity with null updatedAt, When screened, Then default timestamp is provided")
    void testScreenWallet_NullUpdatedAt() {
        fakeRepo.autoSetDates = false;
        BlockchainScreeningRequest request = new BlockchainScreeningRequest(
                "0x5555555555555555555555555555555555555555", "ETHEREUM", false, false, false
        );
        BlockchainScreeningResponse response = blockchainService.screenWallet(request);
        assertThat(response.screenedAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    static class FakeBlockchainScreeningRepository implements BlockchainScreeningRepository {
        private final Map<String, BlockchainScreeningEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<BlockchainScreeningEntity> findByWalletAddressAndNetwork(String walletAddress, String network) {
            return Optional.ofNullable(storage.get(walletAddress.toLowerCase() + ":" + network));
        }

        @Override
        public <S extends BlockchainScreeningEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) {
                    entity.setCreatedAt(LocalDateTime.now());
                }
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getWalletAddress().toLowerCase() + ":" + entity.getNetwork(), entity);
            return entity;
        }

        @Override public Optional<BlockchainScreeningEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<BlockchainScreeningEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<BlockchainScreeningEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(BlockchainScreeningEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends BlockchainScreeningEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends BlockchainScreeningEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends BlockchainScreeningEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<BlockchainScreeningEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public BlockchainScreeningEntity getOne(Long id) { return null; }
        @Override public BlockchainScreeningEntity getById(Long id) { return null; }
        @Override public BlockchainScreeningEntity getReferenceById(Long id) { return null; }
        @Override public <S extends BlockchainScreeningEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends BlockchainScreeningEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends BlockchainScreeningEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends BlockchainScreeningEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends BlockchainScreeningEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends BlockchainScreeningEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends BlockchainScreeningEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends BlockchainScreeningEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<BlockchainScreeningEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<BlockchainScreeningEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
