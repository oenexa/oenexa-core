package org.oenexa.monitoring.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.oenexa.monitoring.dto.DepositTrackingResponse;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.dto.SimulateDepositRequest;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.kafka.FakeDepositEventPublisher;
import org.oenexa.monitoring.repository.BlockchainDepositRepository;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.monitoring.repository.MonitoredChainRepository;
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
@DisplayName("Deposit Processing Service Test Suite")
class DepositProcessingServiceTest {

    @Autowired
    private DepositProcessingService depositService;

    @Autowired
    private BlockchainMonitoringService monitoringService;

    @Autowired
    private MonitoredAddressRepository addressRepository;

    @Autowired
    private BlockchainDepositRepository depositRepository;

    @Autowired
    private MonitoredChainRepository chainRepository;

    @Autowired
    private FakeDepositEventPublisher fakePublisher;

    @BeforeEach
    void setUp() {
        depositRepository.deleteAll();
        addressRepository.deleteAll();
        fakePublisher.clear();
    }

    @Test
    @DisplayName("Given an existing native address, When the scanner sees a deposit, Then retain one observation without a settlement event")
    void holdsDetectedNativeDeposits() {
        // Given
        String address = "0x" + "1".repeat(64);
        addressRepository.save(MonitoredAddressEntity.builder().userId(31L).walletId(32L)
                .blockchain("OENEXA").currency("ONXC").address(address).isActive(true).build());
        var tx = DetectedTransactionDto.builder().txHash("native-deposit").blockchain("OENEXA")
                .currency("ONXC").amount(BigDecimal.ONE).destinationAddress(address)
                .blockNumber(42L).isSuccess(true).build();

        // When
        var observed = depositService.processDetectedTransaction(tx);
        var duplicate = depositService.processDetectedTransaction(tx);
        var updated = depositService.updateDepositConfirmations(tx.getTxHash(), 1000L);

        // Then
        assertEquals(DepositStatus.DETECTED, observed.getStatus());
        assertEquals(observed.getDepositId(), duplicate.getDepositId());
        assertEquals(DepositStatus.DETECTED, updated.getStatus());
        assertNull(updated.getConfirmedAt());
        assertEquals(1, depositRepository.count());
        assertTrue(fakePublisher.getDetectedEvents().isEmpty());
        assertTrue(fakePublisher.getPendingEvents().isEmpty());
        assertTrue(fakePublisher.getConfirmedEvents().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"' onxc ',ETHEREUM", "ETH,' oenexa '", "BTC,ONXC", "ETH,OENEXA_PQC", "ETH,OENEXA_SHIELDED"})
    @DisplayName("Given a native currency or network, When registering or simulating a deposit, Then no address, deposit or event is created")
    void refusesNativeSimulationAndRegistration(String currency, String chain) {
        // Given
        String address = "0x" + "2".repeat(64);
        var registration = RegisterMonitoredAddressRequest.builder().userId(31L).walletId(32L)
                .blockchain(chain).currency(currency).address(address).build();
        var simulation = SimulateDepositRequest.builder().blockchain(chain).currency(currency)
                .destinationAddress(address).amount(BigDecimal.ONE).confirmationCount(1000).build();

        // When
        assertThrows(IllegalArgumentException.class, () -> depositService.registerAddress(registration));
        assertThrows(IllegalArgumentException.class, () -> depositService.processSimulatedDeposit(simulation));

        // Then
        assertEquals(0, addressRepository.count());
        assertEquals(0, depositRepository.count());
        assertTrue(fakePublisher.getConfirmedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given a legacy ONXC entry on Ethereum, When currency is changed, Then reassignment, simulation and later confirmation stay blocked")
    void holdsMislabelledLegacyEntries() {
        // Given
        String address = "0x" + "3".repeat(40);
        addressRepository.save(MonitoredAddressEntity.builder().userId(31L).walletId(32L)
                .blockchain("ETHEREUM").currency("ONXC").address(address).isActive(true).build());
        var tx = DetectedTransactionDto.builder().txHash("legacy-deposit").blockchain("ETHEREUM")
                .currency("ETH").amount(BigDecimal.ONE).destinationAddress(address)
                .blockNumber(42L).isSuccess(true).build();
        var registration = RegisterMonitoredAddressRequest.builder().userId(22L).walletId(2L)
                .blockchain("ETHEREUM").currency("ETH").address(address).build();
        var simulation = SimulateDepositRequest.builder().blockchain("ETHEREUM").currency("ETH")
                .destinationAddress(address).amount(BigDecimal.ONE).confirmationCount(1000).build();

        // When
        assertThrows(IllegalArgumentException.class, () -> depositService.registerAddress(registration));
        assertThrows(IllegalArgumentException.class, () -> depositService.processSimulatedDeposit(simulation));
        depositService.processDetectedTransaction(tx);
        var updated = depositService.updateDepositConfirmations(tx.getTxHash(), 1000L);

        // Then
        assertEquals(DepositStatus.DETECTED, updated.getStatus());
        assertEquals(31L, updated.getUserId());
        assertTrue(fakePublisher.getConfirmedEvents().isEmpty());

        // Given the legacy watch record is no longer available in this test database
        addressRepository.deleteAll();
        // When
        var afterRemoval = depositService.updateDepositConfirmations(tx.getTxHash(), 1001L);
        // Then losing the watch record must never lift the hold
        assertEquals(DepositStatus.DETECTED, afterRemoval.getStatus());
        assertTrue(fakePublisher.getConfirmedEvents().isEmpty());
    }

    @Test
    @DisplayName("Register user deposit address and retrieve by userId")
    void testRegisterAddress() {
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(100001L)
                .walletId(10L)
                .blockchain("BITCOIN")
                .currency("BTC")
                .address("bc1q9xsamplebtcaddress123456789")
                .build());

        List<MonitoredAddressEntity> addrs = depositService.getUserAddresses(100001L);
        assertEquals(1, addrs.size());
        assertEquals("bc1q9xsamplebtcaddress123456789", addrs.get(0).getAddress());
        assertEquals("BITCOIN", addrs.get(0).getBlockchain());
        assertEquals("BTC", addrs.get(0).getCurrency());
    }

    @Test
    @DisplayName("Ignore detected transaction if destination address is not an Oenexa user address")
    void testIgnoreUnmonitoredTransaction() {
        DetectedTransactionDto tx = DetectedTransactionDto.builder()
                .txHash("0xexternal-random-tx")
                .blockchain("ETHEREUM")
                .currency("ETH")
                .amount(new BigDecimal("5.0"))
                .destinationAddress("0xRandomExternalAddressNotInSystem")
                .blockNumber(20000000L)
                .build();

        DepositTrackingResponse res = depositService.processDetectedTransaction(tx);
        assertNull(res);
        assertTrue(depositRepository.findAll().isEmpty());
        assertTrue(fakePublisher.getDetectedEvents().isEmpty());
    }

    @Test
    @DisplayName("Complete deposit lifecycle: DETECTED -> PENDING (1/12) -> CONFIRMED (12/12) -> Event Published")
    void testDepositFullLifecycle() {
        String userEthAddress = "0xmytestuserethereumdepositaddress";
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(100002L)
                .walletId(22L)
                .blockchain("ETHEREUM")
                .currency("ETH")
                .address(userEthAddress)
                .build());

        DetectedTransactionDto tx = DetectedTransactionDto.builder()
                .txHash("0xeth-deposit-tx-12345")
                .blockchain("ETHEREUM")
                .currency("ETH")
                .amount(new BigDecimal("2.500000000000000000"))
                .senderAddress("0xsenderwallet")
                .destinationAddress(userEthAddress)
                .blockNumber(20000000L)
                .blockHash("0xblockhash20000000")
                .isSuccess(true)
                .build();

        // 1. Process initial detection
        DepositTrackingResponse initial = depositService.processDetectedTransaction(tx);
        assertNotNull(initial);
        assertEquals("0xeth-deposit-tx-12345", initial.getTxHash());
        assertEquals(DepositStatus.PENDING, initial.getStatus());
        assertEquals(1, initial.getConfirmationCount());
        assertEquals(12, initial.getRequiredConfirmations());
        assertEquals(100002L, initial.getUserId());

        // Verify events published: 1 detected, 1 pending
        assertEquals(1, fakePublisher.getDetectedEvents().size());
        assertEquals(1, fakePublisher.getPendingEvents().size());
        assertTrue(fakePublisher.getConfirmedEvents().isEmpty());

        // 2. Simulate intermediate block (6 confirmations out of 12)
        DepositTrackingResponse intermediate = depositService.updateDepositConfirmations("0xeth-deposit-tx-12345", 20000005L);
        assertEquals(6, intermediate.getConfirmationCount());
        assertEquals(DepositStatus.PENDING, intermediate.getStatus());

        // 3. Simulate arrival of block 20000012 (13 confirmations >= 12 threshold)
        DepositTrackingResponse confirmed = depositService.updateDepositConfirmations("0xeth-deposit-tx-12345", 20000012L);
        assertEquals(13, confirmed.getConfirmationCount());
        assertEquals(DepositStatus.CONFIRMED, confirmed.getStatus());
        assertNotNull(confirmed.getConfirmedAt());

        // Verify confirmed event published
        assertEquals(1, fakePublisher.getConfirmedEvents().size());
    }

    @Test
    @DisplayName("Single confirmation chain (Cosmos/Ripple) confirms immediately on detection")
    void testImmediateConfirmation() {
        String xrpAddress = "rUserDestinationXrpAddress12345";
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(100003L)
                .walletId(33L)
                .blockchain("RIPPLE")
                .currency("XRP")
                .address(xrpAddress)
                .memoTag("123456789")
                .build());

        DetectedTransactionDto tx = DetectedTransactionDto.builder()
                .txHash("xrp-tx-99999")
                .blockchain("RIPPLE")
                .currency("XRP")
                .amount(new BigDecimal("1000.000000"))
                .destinationAddress(xrpAddress)
                .memoTag("123456789")
                .blockNumber(88000001L)
                .isSuccess(true)
                .build();

        DepositTrackingResponse res = depositService.processDetectedTransaction(tx);
        assertNotNull(res);
        assertEquals(DepositStatus.CONFIRMED, res.getStatus());
        assertEquals(1, res.getConfirmationCount());
        assertEquals(1, res.getRequiredConfirmations());
        assertNotNull(res.getConfirmedAt());

        assertEquals(1, fakePublisher.getDetectedEvents().size());
        assertEquals(1, fakePublisher.getConfirmedEvents().size());
    }

    @Test
    @DisplayName("Given an existing monitored address and deposit queries, When updating address, simulating defaults, and querying records, Then all paths behave consistently")
    void coversAddressUpdateSimulatedDefaultsAndQueries() {
        // Given
        String addr = "0x" + "9".repeat(40);
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(201L).walletId(1L).blockchain("ETHEREUM").currency("ETH").address(addr).build());

        // When: reassigning existing non-native address updates fields in place
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(202L).walletId(2L).blockchain("ETHEREUM").currency("USDT").address(addr).memoTag("m1").build());

        // Then
        assertEquals(1, depositService.getUserAddresses(202L).size());

        // When: detected tx omits currency and blockNumber
        var minimalTx = DetectedTransactionDto.builder()
                .txHash("0xminimal-tx-1").blockchain("ETHEREUM").currency(null)
                .amount(BigDecimal.TEN).destinationAddress(addr).blockNumber(null).isSuccess(true).build();
        DepositTrackingResponse minimal = depositService.processDetectedTransaction(minimalTx);

        // Then
        assertEquals("USDT", minimal.getCurrency());
        assertEquals(0L, minimal.getBlockNumber());
        assertEquals(minimal.getDepositId(), depositService.getDepositById(minimal.getDepositId()).getDepositId());
        assertEquals(minimal.getDepositId(), depositService.getDepositByTxHash("0xminimal-tx-1").getDepositId());
        assertEquals(1, depositService.getDepositsByUser(202L).size());
        assertEquals(1, depositService.getDepositsByStatus(DepositStatus.PENDING).size());

        // When: simulated deposit omits optional fields and confirms immediately
        DepositTrackingResponse simConfirmed = depositService.processSimulatedDeposit(SimulateDepositRequest.builder()
                .blockchain("ETHEREUM").currency("USDT").amount(new BigDecimal("25.00"))
                .destinationAddress(addr).confirmationCount(15).build());
        DepositTrackingResponse simPending = depositService.processSimulatedDeposit(SimulateDepositRequest.builder()
                .blockchain("ETHEREUM").currency("USDT").amount(new BigDecimal("5.00"))
                .destinationAddress("0x" + "8".repeat(40)).txHash(" ").build());

        // Then
        assertEquals(DepositStatus.CONFIRMED, simConfirmed.getStatus());
        assertNotNull(simConfirmed.getTxHash());
        assertEquals("0xExternalSender", simConfirmed.getSenderAddress());
        assertEquals(1000000L, simConfirmed.getBlockNumber());
        assertEquals(DepositStatus.PENDING, simPending.getStatus());
        assertEquals(1, simPending.getConfirmationCount());

        // Confirmed deposit returns idempotently on further confirmation updates
        DepositTrackingResponse unchanged = depositService.updateDepositConfirmations(simConfirmed.getTxHash(), 2000000L);
        assertEquals(DepositStatus.CONFIRMED, unchanged.getStatus());

        // Missing deposits raise DepositNotFoundException
        assertThrows(org.oenexa.monitoring.exception.DepositNotFoundException.class,
                () -> depositService.getDepositByTxHash("0xmissing"));
        assertThrows(org.oenexa.monitoring.exception.DepositNotFoundException.class,
                () -> depositService.getDepositById("DEP-MISSING"));
        assertThrows(org.oenexa.monitoring.exception.DepositNotFoundException.class,
                () -> depositService.updateDepositConfirmations("0xmissing", 10L));
    }
}
