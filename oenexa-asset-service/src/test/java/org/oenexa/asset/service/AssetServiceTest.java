package org.oenexa.asset.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.DuplicateAssetException;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.exception.NetworkNotFoundException;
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
class AssetServiceTest {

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

    @BeforeEach
    void setUp() {
        feeRepository.deleteAll();
        networkRepository.deleteAll();
        assetRepository.deleteAll();
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Successfully create new asset and publish asset.created event")
    void testCreateAssetSuccess() {
        CreateAssetRequest request = CreateAssetRequest.builder()
                .symbol("BTC")
                .name("Bitcoin")
                .decimals(8)
                .iconUrl("https://example.com/btc.png")
                .minDeposit(new BigDecimal("0.0001"))
                .minWithdrawal(new BigDecimal("0.0008"))
                .maxWithdrawal24h(new BigDecimal("50.0"))
                .isBaseQuote(false)
                .build();

        AssetResponse response = assetService.createAsset(request);

        assertNotNull(response.getId());
        assertEquals("BTC", response.getSymbol());
        assertEquals("Bitcoin", response.getName());
        assertEquals(8, response.getDecimals());
        assertEquals(AssetStatus.ENABLED, response.getTradingStatus());
        assertEquals(AssetStatus.ENABLED, response.getDepositStatus());
        assertEquals(AssetStatus.ENABLED, response.getWithdrawalStatus());
        assertEquals(1, eventPublisher.getPublishedEvents().size());
    }

    @Test
    @DisplayName("Fail to create asset with duplicate symbol")
    void testCreateDuplicateAsset() {
        CreateAssetRequest req1 = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .build();
        assetService.createAsset(req1);

        CreateAssetRequest req2 = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum Duplicate")
                .decimals(18)
                .build();

        assertThrows(DuplicateAssetException.class, () -> assetService.createAsset(req2));
    }

    @Test
    @DisplayName("Configure new network for an asset")
    void testConfigureNetwork() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("USDT")
                .name("Tether USD")
                .decimals(6)
                .build();
        assetService.createAsset(req);

        ConfigureNetworkRequest netReq = ConfigureNetworkRequest.builder()
                .blockchain("TRON")
                .networkName("TRON (TRC-20)")
                .contractAddress("TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t")
                .decimals(6)
                .minDeposit(new BigDecimal("10.0"))
                .minWithdrawal(new BigDecimal("10.0"))
                .withdrawalFee(new BigDecimal("1.0"))
                .confirmationCount(12)
                .memoRequired(false)
                .build();

        AssetNetworkResponse netRes = assetService.configureNetwork("USDT", netReq);

        assertNotNull(netRes.getId());
        assertEquals("TRON", netRes.getBlockchain());
        assertEquals("TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t", netRes.getContractAddress());
        assertEquals(new BigDecimal("1.0"), netRes.getWithdrawalFee());

        List<AssetNetworkResponse> networks = assetService.getNetworksBySymbol("USDT");
        assertEquals(1, networks.size());
    }

    @Test
    @DisplayName("Configure and update fee schedule")
    void testConfigureFees() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("SOL")
                .name("Solana")
                .decimals(9)
                .build();
        assetService.createAsset(req);

        ConfigureFeesRequest feeReq = ConfigureFeesRequest.builder()
                .tier("INSTITUTIONAL")
                .makerFeePercent(new BigDecimal("0.0000"))
                .takerFeePercent(new BigDecimal("0.0200"))
                .fixedWithdrawalFee(new BigDecimal("0.005"))
                .percentageWithdrawalFee(BigDecimal.ZERO)
                .build();

        FeeScheduleResponse feeRes = assetService.configureFees("SOL", feeReq);

        assertNotNull(feeRes.getId());
        assertEquals("INSTITUTIONAL", feeRes.getTier());
        assertEquals(new BigDecimal("0.0200"), feeRes.getTakerFeePercent());
    }

    @Test
    @DisplayName("Toggle deposit, withdrawal, and trading statuses")
    void testStatusToggles() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("XRP")
                .name("Ripple")
                .decimals(6)
                .build();
        assetService.createAsset(req);

        AssetResponse depositDisabled = assetService.setDepositStatus("XRP", AssetStatus.DISABLED);
        assertEquals(AssetStatus.DISABLED, depositDisabled.getDepositStatus());

        AssetResponse withdrawDisabled = assetService.setWithdrawalStatus("XRP", AssetStatus.MAINTENANCE);
        assertEquals(AssetStatus.MAINTENANCE, withdrawDisabled.getWithdrawalStatus());

        AssetResponse tradingDisabled = assetService.setTradingStatus("XRP", AssetStatus.DISABLED);
        assertEquals(AssetStatus.DISABLED, tradingDisabled.getTradingStatus());

        List<AssetResponse> active = assetService.getActiveTradingAssets();
        assertTrue(active.isEmpty());
    }

    @Test
    @DisplayName("Validate deposit requirements and throw on invalid amount or disabled status")
    void testValidateDeposit() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("BTC")
                .name("Bitcoin")
                .decimals(8)
                .build();
        assetService.createAsset(req);

        ConfigureNetworkRequest netReq = ConfigureNetworkRequest.builder()
                .blockchain("BITCOIN")
                .networkName("Bitcoin Native SegWit")
                .decimals(8)
                .minDeposit(new BigDecimal("0.0005"))
                .build();
        assetService.configureNetwork("BTC", netReq);

        // Valid deposit amount
        assertDoesNotThrow(() -> assetService.validateDepositSupported("BTC", "BITCOIN", new BigDecimal("0.001")));

        // Below minimum deposit amount
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateDepositSupported("BTC", "BITCOIN", new BigDecimal("0.0001")));

        // Disabled asset deposit
        assetService.setDepositStatus("BTC", AssetStatus.DISABLED);
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateDepositSupported("BTC", "BITCOIN", new BigDecimal("0.001")));
    }

    @Test
    @DisplayName("Validate withdrawal requirements and throw on below minimum or above 24h limit")
    void testValidateWithdrawal() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("ETH")
                .name("Ethereum")
                .decimals(18)
                .maxWithdrawal24h(new BigDecimal("100.0"))
                .build();
        assetService.createAsset(req);

        ConfigureNetworkRequest netReq = ConfigureNetworkRequest.builder()
                .blockchain("ETHEREUM")
                .networkName("Ethereum Mainnet")
                .decimals(18)
                .minWithdrawal(new BigDecimal("0.01"))
                .build();
        assetService.configureNetwork("ETH", netReq);

        // Valid withdrawal
        assertDoesNotThrow(() -> assetService.validateWithdrawalSupported("ETH", "ETHEREUM", new BigDecimal("0.5")));

        // Below minimum withdrawal
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateWithdrawalSupported("ETH", "ETHEREUM", new BigDecimal("0.005")));

        // Exceeds 24h limit
        assertThrows(InvalidAssetOperationException.class,
                () -> assetService.validateWithdrawalSupported("ETH", "ETHEREUM", new BigDecimal("150.0")));
    }

    @Test
    @DisplayName("Throw AssetNotFoundException on non-existent symbol")
    void testAssetNotFound() {
        assertThrows(AssetNotFoundException.class, () -> assetService.getAssetBySymbol("UNKNOWN"));
    }

    @Test
    @DisplayName("Throw NetworkNotFoundException on unconfigured blockchain")
    void testNetworkNotFound() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("ADA")
                .name("Cardano")
                .decimals(6)
                .build();
        assetService.createAsset(req);

        assertThrows(NetworkNotFoundException.class,
                () -> assetService.validateDepositSupported("ADA", "ETHEREUM", new BigDecimal("10.0")));
    }

    @Test
    @DisplayName("Successfully retrieve all 15 listed coins enriched with deep metadata and live market pricing")
    void testGetListedCoinsEnrichedWithDeepMetadataAndLiveMarketStats() {
        List<CoinDetailResponse> coins = assetService.getListedCoins();
        assertNotNull(coins);
        assertEquals(16, coins.size());

        CoinDetailResponse onxc = coins.stream().filter(c -> c.getSymbol().equals("ONXC")).findFirst().orElse(null);
        assertNotNull(onxc);
        assertEquals("Oenexa", onxc.getName());
        assertEquals("https://oenexa.com", onxc.getWebsiteUrl());
        assertEquals("2026-10-01", onxc.getLaunchDate());
        assertEquals(2, onxc.getNetworks().size());
        assertTrue(onxc.getCurrentPriceUsd().compareTo(BigDecimal.ZERO) > 0);

        CoinDetailResponse btc = coins.stream().filter(c -> c.getSymbol().equals("BTC")).findFirst().orElse(null);
        assertNotNull(btc);
        assertEquals("Bitcoin", btc.getName());
        assertEquals("https://bitcoin.org", btc.getWebsiteUrl());
        assertEquals("2009-01-03", btc.getLaunchDate());
        assertEquals("bitcoin", btc.getCoingeckoId());
        assertTrue(btc.getIconUrl().contains("coingecko.com"));
        assertTrue(btc.getCurrentPriceUsd().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(btc.getMarketCapUsd().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(2, btc.getNetworks().size());

        CoinDetailResponse eth = coins.stream().filter(c -> c.getSymbol().equals("ETH")).findFirst().orElse(null);
        assertNotNull(eth);
        assertEquals("Ethereum", eth.getName());
        assertEquals("https://ethereum.org", eth.getWebsiteUrl());
        assertEquals("2015-07-30", eth.getLaunchDate());
        assertEquals(4, eth.getNetworks().size());

        CoinDetailResponse usdt = coins.stream().filter(c -> c.getSymbol().equals("USDT")).findFirst().orElse(null);
        assertNotNull(usdt);
        assertEquals("Tether USD", usdt.getName());
        assertEquals("https://tether.to", usdt.getWebsiteUrl());
        assertEquals("2014-10-06", usdt.getLaunchDate());
        assertEquals(5, usdt.getNetworks().size());
    }

    @Test
    @DisplayName("Successfully retrieve individual coin detail with official website, genesis date, and deep description")
    void testGetCoinDetail() {
        CoinDetailResponse onxcDetail = assetService.getCoinDetail("ONXC");
        assertNotNull(onxcDetail);
        assertEquals("ONXC", onxcDetail.getSymbol());
        assertEquals("Oenexa", onxcDetail.getName());
        assertEquals("https://oenexa.com", onxcDetail.getWebsiteUrl());
        assertTrue(onxcDetail.getDescription().contains("Layer-1 post-quantum"));

        CoinDetailResponse sol = assetService.getCoinDetail("SOL");
        assertNotNull(sol);
        assertEquals("SOL", sol.getSymbol());
        assertEquals("Solana", sol.getName());
        assertEquals("https://solana.com", sol.getWebsiteUrl());
        assertEquals("2020-03-20", sol.getLaunchDate());
        assertTrue(sol.getDescription().contains("Solana"));
        assertTrue(sol.getCurrentPriceUsd().compareTo(BigDecimal.ZERO) > 0);
        assertFalse(sol.getNetworks().isEmpty());
    }

    @Test
    @DisplayName("Create asset with custom website, launch date, description, and coingecko ID")
    void testCreateAssetWithDeepMetadata() {
        CreateAssetRequest req = CreateAssetRequest.builder()
                .symbol("AVAX")
                .name("Avalanche")
                .decimals(18)
                .websiteUrl("https://www.avax.network")
                .launchDate("2020-09-21")
                .coingeckoId("avalanche-2")
                .description("Avalanche is a smart contracts platform.")
                .build();
        AssetResponse res = assetService.createAsset(req);
        assertEquals("https://www.avax.network", res.getWebsiteUrl());
        assertEquals("2020-09-21", res.getLaunchDate());
        assertEquals("avalanche-2", res.getCoingeckoId());
        assertEquals("Avalanche is a smart contracts platform.", res.getDescription());
    }
}
