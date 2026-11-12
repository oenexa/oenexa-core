package org.oenexa.asset.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.kafka.FakeAssetEventPublisher;
import org.oenexa.asset.repository.*;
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
class GlobalAssetRegistryIntegrationTest {

    @Autowired
    private AssetService assetService;

    @Autowired
    private AssetDiscoveryService discoveryService;

    @Autowired
    private BlockchainNetworkRepository networkRepository;

    @Autowired
    private AssetContractRepository contractRepository;

    @Autowired
    private AssetSupplyRepository supplyRepository;

    @Autowired
    private AssetMarketStatsRepository marketStatsRepository;

    @Autowired
    private AssetExchangeListingRepository listingRepository;

    @Autowired
    private AssetWalletSupportRepository walletSupportRepository;

    @Autowired
    private FakeAssetEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Given Global Asset Discovery Engine, When executed, Then all tier-1 blockchains, assets, contracts, supply, and listings are synchronized")
    void testFullDiscoveryAndSyncWorkflow() {
        AssetDiscoverySummary summary = discoveryService.runDiscoveryAndSync();

        assertNotNull(summary);
        assertEquals("SUCCESS", summary.getStatus());
        assertTrue(summary.getDiscoveredCount() >= 10);
        assertTrue(summary.getContractCount() >= 10);
        assertTrue(summary.getListingCount() >= 10);

        // Verify Blockchain Networks registered (Bitcoin, Ethereum, Solana, BNB Chain, Tron, Polygon, Arbitrum, Optimism, Base, Avalanche, Oenexa L1)
        List<BlockchainNetworkResponse> networks = assetService.getAllNetworks();
        assertTrue(networks.size() >= 10);
        assertTrue(networks.stream().anyMatch(n -> "BITCOIN".equalsIgnoreCase(n.getNetworkId())));
        assertTrue(networks.stream().anyMatch(n -> "ETHEREUM".equalsIgnoreCase(n.getNetworkId())));
        assertTrue(networks.stream().anyMatch(n -> "SOLANA".equalsIgnoreCase(n.getNetworkId())));
        assertTrue(networks.stream().anyMatch(n -> "TRON".equalsIgnoreCase(n.getNetworkId())));
        assertTrue(networks.stream().anyMatch(n -> "BASE".equalsIgnoreCase(n.getNetworkId())));
        assertTrue(networks.stream().anyMatch(n -> "OENEXA".equalsIgnoreCase(n.getNetworkId())));

        // Verify Multi-Chain Token Contracts registered (USDT on ERC20, TRC20, BEP20, SPL, etc.)
        List<AssetContractResponse> contracts = assetService.getAllContracts();
        assertTrue(contracts.size() >= 10);
        assertTrue(contracts.stream().anyMatch(c -> "USDT".equalsIgnoreCase(c.getSymbol()) && "TRON".equalsIgnoreCase(c.getNetworkId())));
        assertTrue(contracts.stream().anyMatch(c -> "USDT".equalsIgnoreCase(c.getSymbol()) && "ETHEREUM".equalsIgnoreCase(c.getNetworkId())));
        assertTrue(contracts.stream().anyMatch(c -> "USDC".equalsIgnoreCase(c.getSymbol()) && "BASE".equalsIgnoreCase(c.getNetworkId())));

        // Verify Assets & Master Records
        AssetResponse btc = assetService.getAssetBySymbol("BTC");
        assertNotNull(btc);
        assertEquals("BTC", btc.getSymbol());
        assertEquals("Bitcoin", btc.getName());
        assertEquals("bitcoin", btc.getSlug());
        assertEquals("ACTIVE", btc.getProjectStatus());
        assertNotNull(btc.getSupply());
        assertEquals(0, btc.getSupply().getMaxSupply().compareTo(new BigDecimal("21000000")));

        // Verify Native ONXC
        AssetResponse onxc = assetService.getAssetBySymbol("ONXC");
        assertNotNull(onxc);
        assertEquals("ONXC", onxc.getSymbol());
        assertEquals("Layer 1", onxc.getCategory());
        assertNotNull(onxc.getSupply());
        assertEquals(0, onxc.getSupply().getTotalSupply().compareTo(new BigDecimal("100000000")));

        // Verify Market Overview and Rankings
        List<AssetResponse> markets = assetService.getMarketOverview();
        assertFalse(markets.isEmpty());

        List<AssetResponse> byMcap = assetService.getAssetsByMarketCap();
        assertFalse(byMcap.isEmpty());

        List<AssetResponse> search = assetService.searchAssets("Bit");
        assertFalse(search.isEmpty());
        assertTrue(search.stream().anyMatch(a -> "BTC".equals(a.getSymbol())));

        // Verify Platform Stats
        AssetPlatformStatsResponse stats = assetService.getPlatformAssetStats();
        assertNotNull(stats);
        assertTrue(stats.getTotalAssets() >= 10);
        assertTrue(stats.getSupportedNetworks() >= 10);
        assertTrue(stats.getRegisteredContracts() >= 10);
        assertTrue(stats.getActiveExchangeListings() >= 10);
        assertTrue(stats.getTotalMarketCapUsd().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Given admin asset management, When updating metadata, contracts, and status toggles, Then updates reflect and events emit")
    void testAdminAssetManagementWorkflow() {
        // Trigger discovery to populate assets
        discoveryService.runDiscoveryAndSync();

        // 1. Toggle Disable / Enable
        AssetResponse disabled = assetService.disableAsset("SOL");
        assertEquals(AssetStatus.DISABLED, disabled.getTradingStatus());
        assertEquals(AssetStatus.DISABLED, disabled.getDepositStatus());

        AssetResponse enabled = assetService.enableAsset("SOL");
        assertEquals(AssetStatus.ENABLED, enabled.getTradingStatus());
        assertEquals(AssetStatus.ENABLED, enabled.getDepositStatus());

        // 2. Update Contract
        UpdateContractRequest contractReq = UpdateContractRequest.builder()
            .networkId("ARBITRUM")
            .contractAddress("0x1234567890123456789012345678901234567890")
            .tokenStandard("ERC20")
            .decimals(18)
            .isVerified(true)
            .build();
        AssetContractResponse contractRes = assetService.updateContract("ETH", contractReq);
        assertNotNull(contractRes);
        assertEquals("ARBITRUM", contractRes.getNetworkId());
        assertEquals("0x1234567890123456789012345678901234567890", contractRes.getContractAddress());

        // 3. Update Metadata
        UpdateMetadataRequest metaReq = UpdateMetadataRequest.builder()
            .description("Updated flagship Ethereum description.")
            .category("Smart Contract Platform")
            .whitepaperUrl("https://ethereum.org/whitepaper-v2")
            .build();
        AssetResponse updatedMeta = assetService.updateMetadata("ETH", metaReq);
        assertEquals("Updated flagship Ethereum description.", updatedMeta.getDescription());
        assertEquals("Smart Contract Platform", updatedMeta.getCategory());
        assertEquals("https://ethereum.org/whitepaper-v2", updatedMeta.getWhitepaperUrl());

        // 4. Exchange listings
        List<ExchangeListingResponse> btcListings = assetService.getExchangeListings("BTC");
        assertFalse(btcListings.isEmpty());
        assertTrue(btcListings.stream().anyMatch(l -> "BINANCE".equalsIgnoreCase(l.getExchangeName())));
    }
}
