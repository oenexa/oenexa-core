package org.oenexa.wallet.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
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
@DisplayName("Wallet Lifecycle & Balance Locking BDD Test Suite")
class WalletLifecycleAndLockTest {

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletBalanceRepository walletBalanceRepository;

    @Autowired
    private WalletService walletService;

    @ParameterizedTest
    @EnumSource(WalletType.class)
    @DisplayName("Given valid CreateWalletRequest for any wallet type, When createWallet executes, Then provision wallet and balance")
    void testCreateWallet_AllWalletTypes(WalletType type) {
        CreateWalletRequest request = CreateWalletRequest.builder()
                .userId(100L).walletType(type).currency("USDT").isDefault(type == WalletType.SPOT).build();

        WalletResponse response = walletService.createWallet(request);

        assertNotNull(response.getId());
        assertNotNull(response.getUuid());
        assertEquals(type, response.getWalletType());
        assertEquals("USDT", response.getCurrency());
        assertEquals(WalletStatus.ACTIVE, response.getStatus());
        WalletBalanceEntity balance = walletBalanceRepository.findByWalletId(response.getId()).orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(balance.getTotal()));
    }

    @Test
    @DisplayName("Given existing user wallet, When createWallet is called again for same type/currency, Then throw DuplicateResourceException")
    void testCreateWallet_DuplicateRejection() {
        walletService.createWallet(CreateWalletRequest.builder().userId(101L).walletType(WalletType.CRYPTO).currency("BTC").build());
        assertThrows(DuplicateResourceException.class, () -> walletService.createWallet(
                CreateWalletRequest.builder().userId(101L).walletType(WalletType.CRYPTO).currency("btc").build()));
    }

    @Test
    @DisplayName("Given wallets in repository, When lookup and status updates run, Then return expected DTOs or 404")
    void testWalletLookupAndStatusUpdates() {
        WalletResponse created = walletService.createWallet(
                CreateWalletRequest.builder().userId(102L).walletType(WalletType.FIAT).currency("EUR").isDefault(true).build());
        walletService.createWallet(new CreateWalletRequest(102L, WalletType.FUTURES, "USDT", false));

        assertEquals(created.getId(), walletService.getWalletById(created.getId()).getId());
        assertEquals(created.getUuid(), walletService.getWalletByUuid(created.getUuid()).getUuid());
        assertEquals(1, walletService.getUserWallets(102L, WalletType.FUTURES).size());
        assertEquals(2, walletService.getUserWallets(102L, null).size());
        assertEquals(2, walletService.getWallets(102L).size());

        WalletResponse frozen = walletService.updateWalletStatus(created.getId(), WalletStatus.FROZEN);
        assertEquals(WalletStatus.FROZEN, frozen.getStatus());
        WalletResponse closed = walletService.updateWalletStatus(created.getId(), WalletStatus.CLOSED);
        assertEquals(WalletStatus.CLOSED, closed.getStatus());

        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletById(999999L));
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletByUuid("missing-uuid"));
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletBalance(888888L));
        assertThrows(ResourceNotFoundException.class, () -> walletService.updateWalletStatus(777777L, WalletStatus.SUSPENDED));
    }

    @Test
    @DisplayName("Given user with or without SPOT wallet, When addBalance runs, Then increment SPOT balance cleanly")
    void testAddBalance_ExistingAndNewWallet() {
        walletService.addBalance(105L, "EUR", BigDecimal.valueOf(50));
        walletService.addBalance(105L, "eur", BigDecimal.valueOf(100));

        WalletEntity updated = walletRepository.findByUserIdAndWalletTypeAndCurrency(105L, WalletType.SPOT, "EUR").orElseThrow();
        assertEquals(0, BigDecimal.valueOf(150).compareTo(updated.getBalance()));
        assertEquals(0, BigDecimal.valueOf(150).compareTo(walletService.getWalletBalance(updated.getId()).getTotal()));
    }

    @Test
    @DisplayName("Given active wallet balance, When lockBalance and unlockBalance execute, Then move available <-> locked funds")
    void testLockAndUnlockBalance_Success() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(200L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(200L, "USDT", BigDecimal.valueOf(100));

        WalletBalanceResponse locked = walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(40), "Order #1234");
        assertEquals(0, BigDecimal.valueOf(60).compareTo(locked.getAvailable()));
        assertEquals(0, BigDecimal.valueOf(40).compareTo(locked.getLocked()));

        WalletBalanceResponse unlocked = walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(15), "Cancel order");
        assertEquals(0, BigDecimal.valueOf(75).compareTo(unlocked.getAvailable()));
        assertEquals(0, BigDecimal.valueOf(25).compareTo(unlocked.getLocked()));

        // Null reason default descriptions
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(5), null);
        walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(5), null);
        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertTrue(txs.stream().anyMatch(tx -> "LOCK: Funds locked".equals(tx.getDescription())));
        assertTrue(txs.stream().anyMatch(tx -> "UNLOCK: Funds unlocked".equals(tx.getDescription())));
    }

    @Test
    @DisplayName("Given invalid amounts, inactive/missing wallets, or insufficient funds, When lock/unlock called, Then throw domain exceptions")
    void testLockAndUnlock_ValidationErrors() {
        WalletResponse active = walletService.createWallet(new CreateWalletRequest(201L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(201L, "USDT", BigDecimal.valueOf(20));
        walletService.lockBalance(active.getId(), BigDecimal.valueOf(10), "lock");

        assertThrows(BusinessException.class, () -> walletService.lockBalance(active.getId(), null, "reason"));
        assertThrows(BusinessException.class, () -> walletService.lockBalance(active.getId(), BigDecimal.ZERO, "reason"));
        assertThrows(BusinessException.class, () -> walletService.lockBalance(active.getId(), BigDecimal.valueOf(-5), "reason"));
        assertThrows(ResourceNotFoundException.class, () -> walletService.lockBalance(99999L, BigDecimal.TEN, "reason"));
        assertThrows(InsufficientBalanceException.class, () -> walletService.lockBalance(active.getId(), BigDecimal.valueOf(50), "order"));

        assertThrows(BusinessException.class, () -> walletService.unlockBalance(active.getId(), null, "reason"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(active.getId(), BigDecimal.ZERO, "reason"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(active.getId(), BigDecimal.valueOf(-1), "reason"));
        assertThrows(ResourceNotFoundException.class, () -> walletService.unlockBalance(99999L, BigDecimal.TEN, "reason"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(active.getId(), BigDecimal.valueOf(25), "too much"));

        walletService.updateWalletStatus(active.getId(), WalletStatus.FROZEN);
        assertThrows(BusinessException.class, () -> walletService.lockBalance(active.getId(), BigDecimal.ONE, "frozen"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(active.getId(), BigDecimal.ONE, "frozen"));
    }
}
