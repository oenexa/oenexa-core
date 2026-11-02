package org.oenexa.wallet.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.CreateWalletRequest;
import org.oenexa.wallet.dto.WalletBalanceResponse;
import org.oenexa.wallet.dto.WalletResponse;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Import(WalletService.class)
@DisplayName("WalletService BDD Test Suite")
class WalletServiceTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletBalanceRepository walletBalanceRepository;

    @Autowired
    private WalletService walletService;

    @ParameterizedTest
    @EnumSource(WalletType.class)
    @DisplayName("Given valid CreateWalletRequest for any of the 7 wallet types, When createWallet is executed, Then wallet and companion balance are provisioned")
    void testCreateWallet_AllSevenWalletTypes(WalletType type) {
        // Given: request for distinct wallet type
        CreateWalletRequest request = CreateWalletRequest.builder()
                .userId(100L)
                .walletType(type)
                .currency("USDT")
                .isDefault(type == WalletType.SPOT)
                .build();

        // When: wallet creation is invoked
        WalletResponse response = walletService.createWallet(request);

        // Then: wallet response matches created entity and companion balance exists
        assertNotNull(response.getId());
        assertNotNull(response.getUuid());
        assertEquals(100L, response.getUserId());
        assertEquals(type, response.getWalletType());
        assertEquals("USDT", response.getCurrency());
        assertEquals(WalletStatus.ACTIVE, response.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getLockedBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.getTotalBalance()));

        WalletBalanceEntity balance = walletBalanceRepository.findByWalletId(response.getId()).orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getAvailable()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getLocked()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getTotal()));
    }

    @Test
    @DisplayName("Given existing user wallet with same type and currency, When createWallet is called again, Then DuplicateResourceException is thrown")
    void testCreateWallet_DuplicateRejection() {
        // Given: wallet already created
        CreateWalletRequest req1 = CreateWalletRequest.builder()
                .userId(101L)
                .walletType(WalletType.CRYPTO)
                .currency("BTC")
                .build();
        walletService.createWallet(req1);

        // When & Then: duplicate creation throws DuplicateResourceException
        CreateWalletRequest req2 = CreateWalletRequest.builder()
                .userId(101L)
                .walletType(WalletType.CRYPTO)
                .currency("btc") // lowercase to test uppercase normalization
                .build();

        assertThrows(DuplicateResourceException.class, () -> walletService.createWallet(req2));
    }

    @Test
    @DisplayName("Given existing wallet ID, When getWalletById is invoked, Then returns correct WalletResponse")
    void testGetWalletById_Success() {
        // Given: created wallet
        CreateWalletRequest req = CreateWalletRequest.builder()
                .userId(102L)
                .walletType(WalletType.FIAT)
                .currency("EUR")
                .isDefault(true)
                .build();
        WalletResponse created = walletService.createWallet(req);

        // When: getWalletById is called
        WalletResponse found = walletService.getWalletById(created.getId());

        // Then: response matches created wallet
        assertEquals(created.getId(), found.getId());
        assertEquals(created.getUuid(), found.getUuid());
        assertEquals(WalletType.FIAT, found.getWalletType());
        assertEquals("EUR", found.getCurrency());
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When getWalletById is invoked, Then throws ResourceNotFoundException")
    void testGetWalletById_NotFound() {
        // Given non-existent ID
        Long nonExistentId = 999999L;

        // When & Then: throws ResourceNotFoundException
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletById(nonExistentId));
    }

    @Test
    @DisplayName("Given existing wallet UUID, When getWalletByUuid is invoked, Then returns correct WalletResponse")
    void testGetWalletByUuid_Success() {
        // Given: created wallet
        CreateWalletRequest req = CreateWalletRequest.builder()
                .userId(103L)
                .walletType(WalletType.MARGIN)
                .currency("USD")
                .build();
        WalletResponse created = walletService.createWallet(req);

        // When: getWalletByUuid is called
        WalletResponse found = walletService.getWalletByUuid(created.getUuid());

        // Then: found matches
        assertEquals(created.getId(), found.getId());
        assertEquals(created.getUuid(), found.getUuid());
    }

    @Test
    @DisplayName("Given non-existent wallet UUID, When getWalletByUuid is invoked, Then throws ResourceNotFoundException")
    void testGetWalletByUuid_NotFound() {
        // When & Then: throws ResourceNotFoundException
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletByUuid("non-existent-uuid"));
    }

    @Test
    @DisplayName("Given multiple wallets across types, When getUserWallets is called with and without type filter, Then returns filtered or full list")
    void testGetUserWallets_WithAndWithoutFilter() {
        // Given: 3 wallets for user 104L (2 SPOT, 1 FUTURES)
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.SPOT, "USD", true));
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.SPOT, "BTC", false));
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.FUTURES, "USDT", false));

        // When: querying with FUTURES filter
        List<WalletResponse> futures = walletService.getUserWallets(104L, WalletType.FUTURES);

        // Then: only 1 FUTURES wallet returned
        assertEquals(1, futures.size());
        assertEquals(WalletType.FUTURES, futures.get(0).getWalletType());

        // When: querying all wallets without filter
        List<WalletResponse> all = walletService.getUserWallets(104L, null);

        // Then: 3 wallets returned
        assertEquals(3, all.size());
    }

    @Test
    @DisplayName("Given wallet with balances, When getWalletBalance is invoked, Then returns balance breakdown accurately")
    void testGetWalletBalance_Success() {
        // Given: wallet created and balance added
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(105L, WalletType.SPOT, "ETH", true));
        walletService.addBalance(105L, "ETH", BigDecimal.valueOf(5.5));

        // When: getWalletBalance is called
        WalletBalanceResponse balanceResp = walletService.getWalletBalance(wallet.getId());

        // Then: balance matches
        assertEquals(wallet.getId(), balanceResp.getWalletId());
        assertEquals("ETH", balanceResp.getCurrency());
        assertEquals(0, BigDecimal.valueOf(5.5).compareTo(balanceResp.getAvailable()));
        assertEquals(0, BigDecimal.ZERO.compareTo(balanceResp.getLocked()));
        assertEquals(0, BigDecimal.valueOf(5.5).compareTo(balanceResp.getTotal()));
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When getWalletBalance is called, Then throws ResourceNotFoundException")
    void testGetWalletBalance_NotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletBalance(888888L));
    }

    @Test
    @DisplayName("Given active wallet, When updateWalletStatus is called, Then updates status accurately")
    void testUpdateWalletStatus_Success() {
        // Given: active wallet
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(106L, WalletType.EARN, "SOL", false));
        assertEquals(WalletStatus.ACTIVE, wallet.getStatus());

        // When: status updated to FROZEN
        WalletResponse frozen = walletService.updateWalletStatus(wallet.getId(), WalletStatus.FROZEN);

        // Then: status is FROZEN
        assertEquals(WalletStatus.FROZEN, frozen.getStatus());

        // When: status updated to CLOSED
        WalletResponse closed = walletService.updateWalletStatus(wallet.getId(), WalletStatus.CLOSED);

        // Then: status is CLOSED
        assertEquals(WalletStatus.CLOSED, closed.getStatus());
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When updateWalletStatus is called, Then throws ResourceNotFoundException")
    void testUpdateWalletStatus_NotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.updateWalletStatus(777777L, WalletStatus.SUSPENDED));
    }

    @Test
    @DisplayName("Given existing user wallets in repository, When getWallets is invoked, Then list of user wallets is returned")
    void testGetWallets() {
        // Given: wallet saved in repository
        WalletEntity wallet = new WalletEntity();
        wallet.setUserId(1L);
        wallet.setCurrency("USD");
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setWalletType(WalletEntity.WalletType.SPOT);
        wallet.setStatus(WalletEntity.WalletStatus.ACTIVE);
        wallet.setIsDefault(true);
        walletRepository.save(wallet);

        // When: getWallets is called
        List<WalletEntity> wallets = walletService.getWallets(1L);

        // Then: matching wallet returned
        assertFalse(wallets.isEmpty());
        assertEquals(1, wallets.size());
        assertEquals("USD", wallets.get(0).getCurrency());
    }

    @Test
    @DisplayName("Given existing wallet with initial balance, When addBalance is called, Then balance is incremented accurately")
    void testAddBalance_ExistingWallet() {
        // Given: existing wallet with balance of 100
        WalletEntity wallet = new WalletEntity();
        wallet.setUserId(1L);
        wallet.setCurrency("USD");
        wallet.setBalance(BigDecimal.valueOf(100));
        wallet.setWalletType(WalletEntity.WalletType.SPOT);
        wallet.setStatus(WalletEntity.WalletStatus.ACTIVE);
        wallet.setIsDefault(true);
        walletRepository.save(wallet);

        // When: addBalance is called with 50
        walletService.addBalance(1L, "USD", BigDecimal.valueOf(50));

        // Then: updated balance is 150
        WalletEntity updatedWallet = walletRepository.findByUserIdAndCurrency(1L, "USD").orElseThrow();
        assertEquals(0, BigDecimal.valueOf(150).compareTo(updatedWallet.getBalance()));
    }

    @Test
    @DisplayName("Given no existing wallet for user and currency, When addBalance is called, Then new wallet is provisioned with balance")
    void testAddBalance_NewWallet() {
        // Given: no existing wallet for EUR

        // When: addBalance is called for new currency
        walletService.addBalance(1L, "EUR", BigDecimal.valueOf(50));

        // Then: new wallet created with SPOT type and correct balance
        WalletEntity newWallet = walletRepository.findByUserIdAndCurrency(1L, "EUR").orElseThrow();
        assertEquals(0, BigDecimal.valueOf(50).compareTo(newWallet.getBalance()));
        assertEquals(WalletEntity.WalletType.SPOT, newWallet.getWalletType());
    }

    @Test
    @DisplayName("Given WalletBalanceEntity with various available and locked values, When getTotal is called, Then calculates correctly")
    void testWalletBalanceEntity_GetTotal() {
        // Available + locked
        WalletBalanceEntity b1 = WalletBalanceEntity.builder()
                .available(BigDecimal.valueOf(100))
                .locked(BigDecimal.valueOf(25))
                .build();
        assertEquals(0, BigDecimal.valueOf(125).compareTo(b1.getTotal()));

        // Available only
        WalletBalanceEntity b2 = WalletBalanceEntity.builder()
                .available(BigDecimal.valueOf(50))
                .locked(null)
                .build();
        assertEquals(0, BigDecimal.valueOf(50).compareTo(b2.getTotal()));

        // Both null
        WalletBalanceEntity b3 = WalletBalanceEntity.builder()
                .available(null)
                .locked(null)
                .build();
        assertEquals(0, BigDecimal.ZERO.compareTo(b3.getTotal()));
    }
}
