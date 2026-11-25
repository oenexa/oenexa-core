package org.oenexa.asset.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.kafka.FakeAssetEventPublisher;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Asset Service Edge Case and Branch Coverage Suite")
class AssetBranchCoverageTest {

    @Autowired
    private AssetService assetService;

    @Autowired
    private AssetRepository assetRepository;

    @Autowired
    private AssetNetworkRepository networkRepository;

    @Autowired
    private FeeScheduleRepository feeRepository;

    @Autowired
    private FakeAssetEventPublisher eventPublisher;

    @Autowired
    private CoinMarketDataService coinMarketDataService;

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Given existing asset and network, When reconfiguring and toggling network statuses, Then all update branches execute")
    void testNetworkAndFeeUpdatesAndValidationBranches() {
        // Given
        assertTrue(assetService.getAllAssets().isEmpty());
        AssetResponse created = assetService.createAsset(CreateAssetRequest.builder()
                .symbol("ADA")
                .name("Cardano")
                .decimals(6)
                .build());
        assertNotNull(assetService.getAssetById(created.getId()));
        assertThrows(AssetNotFoundException.class, () -> assetService.getAssetById(999_999L));

        // When - create then update network
        ConfigureNetworkRequest net1 = ConfigureNetworkRequest.builder()
                .blockchain("CARDANO")
                .networkName("Cardano Mainnet")
                .decimals(6)
                .build();
        assetService.configureNetwork("ADA", net1);

        ConfigureNetworkRequest net2 = ConfigureNetworkRequest.builder()
                .blockchain("CARDANO")
                .networkName("Cardano Shelley")
                .decimals(6)
                .minDeposit(new BigDecimal("1.0"))
                .minWithdrawal(new BigDecimal("2.0"))
                .withdrawalFee(new BigDecimal("0.5"))
                .confirmationCount(15)
                .memoRequired(false)
                .gasLimit(0L)
                .build();
        AssetNetworkResponse updatedNet = assetService.configureNetwork("ADA", net2);
        assertEquals("Cardano Shelley", updatedNet.getNetworkName());

        // When - create then update fees
        assetService.configureFees("ADA", ConfigureFeesRequest.builder().tier("VIP1").build());
        FeeScheduleResponse updatedFee = assetService.configureFees("ADA", ConfigureFeesRequest.builder()
                .tier("VIP1")
                .makerFeePercent(new BigDecimal("0.01"))
                .takerFeePercent(new BigDecimal("0.02"))
                .fixedWithdrawalFee(new BigDecimal("0.5"))
                .percentageWithdrawalFee(new BigDecimal("0.001"))
                .build());
        assertEquals("VIP1", updatedFee.getTier());
        assertEquals(1, assetService.getFeeSchedulesBySymbol("ADA").size());

        // Network status validation
        assetService.validateDepositSupported("ADA", "CARDANO", null);
        assetService.validateWithdrawalSupported("ADA", "CARDANO", null);

        assetService.setNetworkDepositStatus("ADA", "CARDANO", AssetStatus.DISABLED);
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateDepositSupported("ADA", "CARDANO", new BigDecimal("5.0")));

        assetService.setNetworkWithdrawalStatus("ADA", "CARDANO", AssetStatus.DISABLED);
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateWithdrawalSupported("ADA", "CARDANO", new BigDecimal("5.0")));

        assetService.setWithdrawalStatus("ADA", AssetStatus.DISABLED);
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateWithdrawalSupported("ADA", "CARDANO", new BigDecimal("5.0")));

        // Blank search + market data edge cases
        assertEquals(1, assetService.searchAssets("   ").size());
        assertNotNull(coinMarketDataService.getMarketStats(null));
        assertNotNull(coinMarketDataService.getMarketStats("NEWTOKEN"));
        assertFalse(assetService.getTrendingAssets().isEmpty());
        assertNotNull(assetService.getTopGainers());
        assertNotNull(assetService.getTopLosers());
    }
}
