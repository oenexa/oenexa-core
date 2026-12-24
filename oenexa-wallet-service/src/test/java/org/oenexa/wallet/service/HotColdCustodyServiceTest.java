package org.oenexa.wallet.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.wallet.dto.CustodySweepRequest;
import org.oenexa.wallet.dto.CustodySweepResponse;
import org.oenexa.wallet.dto.CustodyVaultResponse;
import org.oenexa.wallet.dto.RebalanceCustodyResponse;
import org.oenexa.wallet.entity.CustodyVaultEntity;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultStatus;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultType;
import org.oenexa.wallet.kafka.FakeWalletEventPublisher;
import org.oenexa.wallet.repository.CustodySweepRepository;
import org.oenexa.wallet.repository.CustodyVaultRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
@DisplayName("HotColdCustodyService Institutional Zero-Mock Tests")
class HotColdCustodyServiceTest {

    @Autowired
    private CustodyVaultRepository custodyVaultRepository;

    @Autowired
    private CustodySweepRepository custodySweepRepository;

    private FakeWalletEventPublisher fakeEventPublisher;
    private HotColdCustodyService custodyService;

    @BeforeEach
    void setUp() {
        fakeEventPublisher = new FakeWalletEventPublisher();
        custodyService = new HotColdCustodyService(
                custodyVaultRepository,
                custodySweepRepository,
                fakeEventPublisher
        );
        custodyService.initDefaultVaultsIfEmpty();
    }

    @Test
    @DisplayName("Given an ONXC currency or native network, When a custody sweep is requested, Then the native guard rejects it before recording a sweep")
    void blocksUnsupportedNativeCustodySweeps() {
        // Given
        long previousSweepCount = custodySweepRepository.count();
        var nativeCurrency = CustodySweepRequest.builder().currency(" onxc ").blockchain("Ethereum")
                .sourceAddress("source").sourceType("HOT_WALLET").destinationType("COLD").amount(BigDecimal.ONE).build();
        var nativeChain = CustodySweepRequest.builder().currency("ETH").blockchain(" oenexa_shielded ")
                .sourceAddress("source").sourceType("HOT_WALLET").destinationType("COLD").amount(BigDecimal.ONE).build();

        // When
        var currencyFailure = assertThrowsExactly(BusinessException.class, () -> custodyService.executeSweep(nativeCurrency));
        var chainFailure = assertThrowsExactly(BusinessException.class, () -> custodyService.executeSweep(nativeChain));

        // Then
        assertTrue(currencyFailure.getMessage().contains("ONXC"));
        assertEquals(currencyFailure.getMessage(), chainFailure.getMessage());
        assertEquals(previousSweepCount, custodySweepRepository.count());
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given a native source vault, When a sweep declares a different currency, Then custody rejects it before mutating either vault")
    void preservesNativeSourceEvenWhenTheRequestDeclaresAnotherChain() {
        // Given
        var source = custodyVaultRepository.findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "BTC", "Bitcoin")
                .orElseThrow();
        source.setCurrency("ONXC");
        source.setBlockchain("OENEXA");
        custodyVaultRepository.saveAndFlush(source);
        var destination = custodyVaultRepository.findByVaultTypeAndCurrencyAndBlockchain(VaultType.COLD, "ETH", "Ethereum")
                .orElseThrow();
        var initialSource = source.getBalance();
        var initialDestination = destination.getBalance();
        var sweepCount = custodySweepRepository.count();
        var request = CustodySweepRequest.builder().currency("ETH").blockchain("Ethereum")
                .sourceAddress(source.getAddress()).sourceType("HOT_WALLET").destinationType("COLD")
                .amount(BigDecimal.ONE).build();

        // When
        var failure = assertThrowsExactly(BusinessException.class, () -> custodyService.executeSweep(request));

        // Then
        assertTrue(failure.getMessage().contains("ONXC"));
        assertEquals(sweepCount, custodySweepRepository.count());
        assertEquals(initialSource, source.getBalance());
        assertEquals(initialDestination, destination.getBalance());
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given unpaired hot and cold vaults, When rebalancing is requested, Then custody changes are rejected")
    void rejectsUnpairedVaults() {
        // Given
        var coldVault = custodyVaultRepository.findByVaultTypeAndCurrencyAndBlockchain(VaultType.COLD, "ETH", "Ethereum")
                .orElseThrow();
        coldVault.setCurrency("COLD_ONLY");
        custodyVaultRepository.saveAndFlush(coldVault);

        // When
        var noHotVault = assertThrows(BusinessException.class, () -> custodyService.rebalanceCustody(" cold_only "));
        var noColdVault = assertThrows(BusinessException.class, () -> custodyService.rebalanceCustody("ETH"));

        // Then
        assertTrue(noHotVault.getMessage().contains("Hot Vault not configured"));
        assertTrue(noColdVault.getMessage().contains("Cold Vault not configured"));
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Should retrieve pre-seeded vaults across 15 premier assets")
    void testGetAllVaults() {
        List<CustodyVaultResponse> vaults = custodyService.getAllVaults();
        assertNotNull(vaults);
        assertFalse(vaults.isEmpty(), "Pre-seeded vaults must be loaded from Flyway migration");

        // Verify BTC and USDT Cold and Hot vaults exist
        assertTrue(vaults.stream().anyMatch(v -> "BTC".equals(v.currency()) && "COLD".equals(v.vaultType())));
        assertTrue(vaults.stream().anyMatch(v -> "BTC".equals(v.currency()) && "HOT".equals(v.vaultType())));
        assertTrue(vaults.stream().anyMatch(v -> "USDT".equals(v.currency()) && "COLD".equals(v.vaultType())));
        assertTrue(vaults.stream().anyMatch(v -> "USDT".equals(v.currency()) && "HOT".equals(v.vaultType())));
    }

    @Test
    @DisplayName("Should retrieve vaults filtered by currency")
    void testGetVaultsByCurrency() {
        List<CustodyVaultResponse> ethVaults = custodyService.getVaultsByCurrency("ETH");
        assertNotNull(ethVaults);
        assertFalse(ethVaults.isEmpty());
        assertTrue(ethVaults.stream().allMatch(v -> "ETH".equals(v.currency())));
    }

    @Test
    @DisplayName("Should execute custody sweep and update balances immutably")
    void testExecuteSweep() {
        // Find existing Hot BTC Vault
        CustodyVaultEntity hotVault = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "BTC", "Bitcoin")
                .orElseThrow();
        BigDecimal initialHotBal = hotVault.getBalance();

        CustodyVaultEntity coldVault = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.COLD, "BTC", "Bitcoin")
                .orElseThrow();
        BigDecimal initialColdBal = coldVault.getBalance();

        BigDecimal sweepAmount = new BigDecimal("2.500000000000000000");

        CustodySweepRequest request = CustodySweepRequest.builder()
                .sourceAddress(hotVault.getAddress())
                .sourceType("HOT_WALLET")
                .destinationType("COLD")
                .currency("BTC")
                .blockchain("Bitcoin")
                .amount(sweepAmount)
                .build();

        // When
        CustodySweepResponse response = custodyService.executeSweep(request);

        // Then
        assertNotNull(response);
        assertNotNull(response.sweepUuid());
        assertEquals("CONFIRMED", response.status());
        assertEquals(sweepAmount, response.amount());
        assertNotNull(response.txHash());

        // Verify database updates
        CustodyVaultEntity updatedHot = custodyVaultRepository.findById(hotVault.getId()).orElseThrow();
        CustodyVaultEntity updatedCold = custodyVaultRepository.findById(coldVault.getId()).orElseThrow();

        assertEquals(initialHotBal.subtract(sweepAmount), updatedHot.getBalance());
        assertEquals(initialColdBal.add(sweepAmount), updatedCold.getBalance());

        // Verify Kafka event
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> EventTopics.CUSTODY_SWEEP_COMPLETED.equals(e.eventType())));
    }

    @Test
    @DisplayName("Should analyze and enforce 95% Cold / 5% Hot threshold policy")
    void testRebalanceCustody_WhenBalanced() {
        // For pre-seeded BTC (950 cold, 50 hot => exactly 95%/5%)
        RebalanceCustodyResponse response = custodyService.rebalanceCustody("BTC");
        assertNotNull(response);
        assertEquals("BTC", response.currency());
        assertEquals(new BigDecimal("0.9500"), response.coldRatio());
        assertEquals(new BigDecimal("0.0500"), response.hotRatio());
        assertFalse(response.rebalanceRequired(), "Pre-seeded 95/5 balances should not require rebalancing");
    }

    @Test
    @DisplayName("Should sweep excess hot liquidity to cold storage when hot ratio exceeds 5%")
    void testRebalanceCustody_WhenHotExcess() {
        // Artificially increase hot vault balance to 200 BTC (cold 950, total 1150 => hot ~17.4%)
        CustodyVaultEntity hotVault = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "BTC", "Bitcoin")
                .orElseThrow();
        hotVault.setBalance(new BigDecimal("200.000000000000000000"));
        custodyVaultRepository.save(hotVault);

        // When
        RebalanceCustodyResponse response = custodyService.rebalanceCustody("BTC");

        // Then
        assertTrue(response.rebalanceRequired());
        assertFalse(response.sweepsTriggered().isEmpty());
        assertTrue(response.actionTaken().contains("Swept excess liquidity"));

        // Verify new ratio is approximately 95/5
        CustodyVaultEntity finalHot = custodyVaultRepository.findById(hotVault.getId()).orElseThrow();
        BigDecimal total = finalHot.getBalance().add(custodyVaultRepository.findByVaultTypeAndCurrencyAndBlockchain(VaultType.COLD, "BTC", "Bitcoin").orElseThrow().getBalance());
        BigDecimal finalHotRatio = finalHot.getBalance().divide(total, 2, java.math.RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("0.05"), finalHotRatio);
    }

    @Test
    @DisplayName("Given hot deficit, zero vault totals, missing vaults, and sweep queries, When custody operations run, Then cover all branches")
    void testHotDeficitReplenishSweepsAndEdgeCases() {
        // Hot deficit (hot = 0, cold = 950 -> replenish from cold to hot)
        CustodyVaultEntity hotEth = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.HOT, "ETH", "Ethereum").orElseThrow();
        hotEth.setBalance(BigDecimal.ZERO);
        custodyVaultRepository.save(hotEth);

        RebalanceCustodyResponse replenished = custodyService.rebalanceCustody("ETH");
        assertTrue(replenished.rebalanceRequired());
        assertTrue(replenished.actionTaken().contains("Replenished Hot Vault"));

        // getSweeps with and without filter
        assertFalse(custodyService.getSweeps("ETH").isEmpty());
        assertFalse(custodyService.getSweeps(null).isEmpty());
        assertFalse(custodyService.getSweeps("  ").isEmpty());

        // Zero balance vault check + null currency fallback
        CustodyVaultEntity coldEth = custodyVaultRepository
                .findByVaultTypeAndCurrencyAndBlockchain(VaultType.COLD, "ETH", "Ethereum").orElseThrow();
        hotEth.setBalance(BigDecimal.ZERO);
        coldEth.setBalance(BigDecimal.ZERO);
        custodyVaultRepository.save(hotEth);
        custodyVaultRepository.save(coldEth);
        assertFalse(custodyService.rebalanceCustody("ETH").rebalanceRequired());
        assertEquals("USDT", custodyService.rebalanceCustody(null).currency());

        // Invalid sweep & missing vaults
        assertThrows(org.oenexa.common.exception.BusinessException.class, () -> custodyService.executeSweep(
                CustodySweepRequest.builder().amount(BigDecimal.ZERO).currency("BTC").blockchain("Bitcoin").destinationType("COLD").build()));
        assertThrows(org.oenexa.common.exception.ResourceNotFoundException.class, () -> custodyService.executeSweep(
                CustodySweepRequest.builder().amount(BigDecimal.ONE).currency("UNKNOWN").blockchain("UnknownChain").destinationType("COLD").sourceAddress("0xnone").sourceType("HOT").build()));
        assertThrows(org.oenexa.common.exception.BusinessException.class, () -> custodyService.rebalanceCustody("MISSING_COIN"));
    }
}
