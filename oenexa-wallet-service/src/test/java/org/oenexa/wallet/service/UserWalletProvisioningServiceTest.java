package org.oenexa.wallet.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.event.EventTopics;
import org.oenexa.wallet.dto.UserWalletProvisionResponse;
import org.oenexa.wallet.dto.UserWalletSummaryDto;
import org.oenexa.wallet.entity.WalletAddressEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.kafka.FakeWalletEventPublisher;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
@DisplayName("UserWalletProvisioningService Zero-Mock Tests")
class UserWalletProvisioningServiceTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletBalanceRepository walletBalanceRepository;

    @Autowired
    private WalletAddressRepository walletAddressRepository;

    private FakeWalletEventPublisher fakeEventPublisher;
    private UserWalletProvisioningService provisioningService;

    private static final Long TEST_USER_ID = 100001L;

    @BeforeEach
    void setUp() {
        walletAddressRepository.deleteAll();
        walletBalanceRepository.deleteAll();
        walletRepository.deleteAll();

        fakeEventPublisher = new FakeWalletEventPublisher();
        provisioningService = new UserWalletProvisioningService(
                walletRepository,
                walletBalanceRepository,
                walletAddressRepository,
                fakeEventPublisher
        );
    }

    @Test
    @DisplayName("Given a legacy address without status, When its owner reprovisions and lists wallets, Then its stored address is reused without generating an ONXC address")
    void preservesLegacyAddressesWithoutInventingNativeBindings() {
        // Given
        var localService = new UserWalletProvisioningService(
                walletRepository, walletBalanceRepository, walletAddressRepository, null);
        localService.provisionUserWallets(TEST_USER_ID);
        var legacy = walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(TEST_USER_ID, "ETH", "Ethereum")
                .orElseThrow();
        legacy.setStatus(null);
        walletAddressRepository.saveAndFlush(legacy);

        // When
        var provisioned = localService.provisionUserWallets(TEST_USER_ID);
        var listed = localService.getUserAddresses(TEST_USER_ID);

        // Then
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), listed.size());
        assertTrue(listed.stream().noneMatch(entry -> "ONXC".equals(entry.currency())));
        for (var addresses : List.of(provisioned.wallets(), listed)) {
            var eth = addresses.stream().filter(entry -> "ETH".equals(entry.currency())).findFirst().orElseThrow();
            assertEquals(legacy.getAddress(), eth.address());
            assertEquals("ACTIVE", eth.status());
        }
    }

    @Test
    @DisplayName("Given verified user ID, When provisionUserWallets is executed, Then provisions all 15 premier assets and emits events")
    void testProvisionUserWallets_Success() {
        // When
        UserWalletProvisionResponse response = provisioningService.provisionUserWallets(TEST_USER_ID);

        // Then
        assertNotNull(response);
        assertEquals(TEST_USER_ID, response.userId());
        assertEquals("ACTIVE", response.status());
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), response.provisionedAddressesCount());
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), response.wallets().size());

        // Verify wallets in DB
        List<WalletEntity> userWallets = walletRepository.findByUserId(TEST_USER_ID);
        assertFalse(userWallets.isEmpty());

        // Verify addresses in DB
        List<WalletAddressEntity> addresses = walletAddressRepository.findByUserId(TEST_USER_ID);
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), addresses.size());

        // Verify key premier assets are present
        assertTrue(addresses.stream().anyMatch(a -> "BTC".equals(a.getCurrency()) && a.getAddress().startsWith("bc1q")));
        assertTrue(addresses.stream().anyMatch(a -> "ETH".equals(a.getCurrency()) && a.getAddress().startsWith("0x")));
        assertTrue(addresses.stream().anyMatch(a -> "USDT".equals(a.getCurrency()) && "Tron".equals(a.getBlockchain()) && a.getAddress().startsWith("T")));
        assertTrue(addresses.stream().anyMatch(a -> "XRP".equals(a.getCurrency()) && a.getAddress().startsWith("r") && a.getAddressTag() != null));
        assertTrue(addresses.stream().anyMatch(a -> "DOGE".equals(a.getCurrency()) && a.getAddress().startsWith("D")));
        assertTrue(addresses.stream().anyMatch(a -> "ATOM".equals(a.getCurrency()) && a.getAddress().startsWith("cosmos1") && a.getAddressTag() != null));

        // Verify Kafka events dispatched
        assertFalse(fakeEventPublisher.getPublishedEvents().isEmpty());
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> EventTopics.WALLET_CREATED.equals(e.eventType())));
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> EventTopics.WALLET_ASSIGNED.equals(e.eventType())));
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> EventTopics.WALLET_ACTIVATED.equals(e.eventType())));
    }

    @Test
    @DisplayName("Given existing user wallets, When provisionUserWallets is called again, Then operation is idempotent without duplicates")
    void testProvisionUserWallets_Idempotent() {
        // First provision
        UserWalletProvisionResponse first = provisioningService.provisionUserWallets(TEST_USER_ID);
        int initialCount = first.provisionedAddressesCount();

        // Second provision
        UserWalletProvisionResponse second = provisioningService.provisionUserWallets(TEST_USER_ID);
        assertEquals(initialCount, second.provisionedAddressesCount());

        List<WalletAddressEntity> addresses = walletAddressRepository.findByUserId(TEST_USER_ID);
        assertEquals(initialCount, addresses.size(), "Addresses must not be duplicated on repeated calls");
    }

    @Test
    @DisplayName("Given provisioned user, When getUserAddresses is called, Then returns all user deposit addresses")
    void testGetUserAddresses() {
        provisioningService.provisionUserWallets(TEST_USER_ID);

        List<UserWalletSummaryDto> list = provisioningService.getUserAddresses(TEST_USER_ID);
        assertNotNull(list);
        assertEquals(UserWalletProvisioningService.SUPPORTED_NETWORKS.size(), list.size());
    }

    @Test
    @DisplayName("Given null user ID or unprovisioned user, When queried or provisioned, Then enforce guards and return empty list")
    void testProvisionUserWallets_NullAndEmptyQueries() {
        assertThrows(IllegalArgumentException.class, () -> provisioningService.provisionUserWallets(null));
        assertTrue(provisioningService.getUserAddresses(999999L).isEmpty());
    }
}
