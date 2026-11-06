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
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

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
    private WalletTransactionRepository walletTransactionRepository;

    @Autowired
    private org.oenexa.wallet.repository.WalletAddressRepository walletAddressRepository;

    @Autowired
    private WalletService walletService;

    @ParameterizedTest
    @EnumSource(WalletType.class)
    @DisplayName("Given valid CreateWalletRequest for any wallet type (SPOT, MARGIN, FUTURES, FUNDING, EARN, POOL, BOT, etc.), When createWallet is executed, Then wallet and companion balance are provisioned")
    void testCreateWallet_AllWalletTypes(WalletType type) {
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
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletById(999999L));
    }

    @Test
    @DisplayName("Given existing wallet UUID, When getWalletByUuid is invoked, Then returns correct WalletResponse")
    void testGetWalletByUuid_Success() {
        CreateWalletRequest req = CreateWalletRequest.builder()
                .userId(103L)
                .walletType(WalletType.MARGIN)
                .currency("USD")
                .build();
        WalletResponse created = walletService.createWallet(req);

        WalletResponse found = walletService.getWalletByUuid(created.getUuid());

        assertEquals(created.getId(), found.getId());
        assertEquals(created.getUuid(), found.getUuid());
    }

    @Test
    @DisplayName("Given non-existent wallet UUID, When getWalletByUuid is invoked, Then throws ResourceNotFoundException")
    void testGetWalletByUuid_NotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletByUuid("non-existent-uuid"));
    }

    @Test
    @DisplayName("Given multiple wallets across types, When getUserWallets is called with and without type filter, Then returns filtered or full list")
    void testGetUserWallets_WithAndWithoutFilter() {
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.SPOT, "USD", true));
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.SPOT, "BTC", false));
        walletService.createWallet(new CreateWalletRequest(104L, WalletType.FUTURES, "USDT", false));

        List<WalletResponse> futures = walletService.getUserWallets(104L, WalletType.FUTURES);
        assertEquals(1, futures.size());
        assertEquals(WalletType.FUTURES, futures.get(0).getWalletType());

        List<WalletResponse> all = walletService.getUserWallets(104L, null);
        assertEquals(3, all.size());
    }

    @Test
    @DisplayName("Given wallet with balances, When getWalletBalance is invoked, Then returns balance breakdown accurately")
    void testGetWalletBalance_Success() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(105L, WalletType.SPOT, "ETH", true));
        walletService.addBalance(105L, "ETH", BigDecimal.valueOf(5.5));

        WalletBalanceResponse balanceResp = walletService.getWalletBalance(wallet.getId());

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
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(106L, WalletType.EARN, "SOL", false));
        assertEquals(WalletStatus.ACTIVE, wallet.getStatus());

        WalletResponse frozen = walletService.updateWalletStatus(wallet.getId(), WalletStatus.FROZEN);
        assertEquals(WalletStatus.FROZEN, frozen.getStatus());

        WalletResponse closed = walletService.updateWalletStatus(wallet.getId(), WalletStatus.CLOSED);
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
        WalletEntity wallet = new WalletEntity();
        wallet.setUserId(1L);
        wallet.setCurrency("USD");
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setWalletType(WalletType.SPOT);
        wallet.setStatus(WalletStatus.ACTIVE);
        wallet.setIsDefault(true);
        walletRepository.save(wallet);

        List<WalletEntity> wallets = walletService.getWallets(1L);
        assertFalse(wallets.isEmpty());
        assertEquals(1, wallets.size());
        assertEquals("USD", wallets.get(0).getCurrency());
    }

    @Test
    @DisplayName("Given existing wallet with initial balance, When addBalance is called, Then balance is incremented accurately")
    void testAddBalance_ExistingWallet() {
        WalletEntity wallet = new WalletEntity();
        wallet.setUserId(1L);
        wallet.setCurrency("USD");
        wallet.setBalance(BigDecimal.valueOf(100));
        wallet.setWalletType(WalletType.SPOT);
        wallet.setStatus(WalletStatus.ACTIVE);
        wallet.setIsDefault(true);
        walletRepository.save(wallet);

        walletService.addBalance(1L, "USD", BigDecimal.valueOf(50));

        WalletEntity updatedWallet = walletRepository.findByUserIdAndCurrency(1L, "USD").orElseThrow();
        assertEquals(0, BigDecimal.valueOf(150).compareTo(updatedWallet.getBalance()));
    }

    @Test
    @DisplayName("Given no existing wallet for user and currency, When addBalance is called, Then new wallet is provisioned with balance")
    void testAddBalance_NewWallet() {
        walletService.addBalance(1L, "EUR", BigDecimal.valueOf(50));

        WalletEntity newWallet = walletRepository.findByUserIdAndCurrency(1L, "EUR").orElseThrow();
        assertEquals(0, BigDecimal.valueOf(50).compareTo(newWallet.getBalance()));
        assertEquals(WalletType.SPOT, newWallet.getWalletType());
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Lock & Unlock Balance BDD Tests
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Given active wallet with available balance, When lockBalance is called, Then available is reduced and locked is increased")
    void testLockBalance_Success() {
        // Given: wallet with 100 USDT available
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(200L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(200L, "USDT", BigDecimal.valueOf(100));

        // When: locking 40 USDT for open order
        WalletBalanceResponse balance = walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(40), "Order #1234");

        // Then: available is 60, locked is 40, total is 100
        assertEquals(0, BigDecimal.valueOf(60).compareTo(balance.getAvailable()));
        assertEquals(0, BigDecimal.valueOf(40).compareTo(balance.getLocked()));
        assertEquals(0, BigDecimal.valueOf(100).compareTo(balance.getTotal()));

        // And transaction record was created
        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertFalse(txs.isEmpty());
        assertEquals(0, BigDecimal.valueOf(40).compareTo(txs.get(0).getAmount()));
        assertTrue(txs.get(0).getDescription().contains("LOCK"));
    }

    @Test
    @DisplayName("Given invalid or non-positive amount, When lockBalance is called, Then BusinessException is thrown")
    void testLockBalance_InvalidAmount() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(201L, WalletType.SPOT, "USDT", true));
        assertThrows(BusinessException.class, () -> walletService.lockBalance(wallet.getId(), null, "reason"));
        assertThrows(BusinessException.class, () -> walletService.lockBalance(wallet.getId(), BigDecimal.ZERO, "reason"));
        assertThrows(BusinessException.class, () -> walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(-5), "reason"));
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When lockBalance is called, Then ResourceNotFoundException is thrown")
    void testLockBalance_WalletNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.lockBalance(99999L, BigDecimal.valueOf(10), "reason"));
    }

    @Test
    @DisplayName("Given inactive wallet, When lockBalance is called, Then BusinessException is thrown")
    void testLockBalance_WalletNotActive() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(202L, WalletType.SPOT, "USDT", true));
        walletService.updateWalletStatus(wallet.getId(), WalletStatus.FROZEN);
        assertThrows(BusinessException.class, () -> walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(10), "reason"));
    }

    @Test
    @DisplayName("Given insufficient available balance, When lockBalance is called, Then InsufficientBalanceException is thrown")
    void testLockBalance_InsufficientAvailable() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(203L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(203L, "USDT", BigDecimal.valueOf(20));

        assertThrows(InsufficientBalanceException.class, () ->
                walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(50), "order"));
    }

    @Test
    @DisplayName("Given wallet with locked balance, When unlockBalance is called, Then locked decreases and available increases")
    void testUnlockBalance_Success() {
        // Given: wallet with 100 USDT, 40 locked
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(204L, WalletType.MARGIN, "USDT", true));
        walletService.addBalance(204L, "USDT", BigDecimal.valueOf(100));
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(40), "Margin lock");

        // When: unlocking 15 USDT
        WalletBalanceResponse balance = walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(15), "Cancel order");

        // Then: available is 75, locked is 25, total is 100
        assertEquals(0, BigDecimal.valueOf(75).compareTo(balance.getAvailable()));
        assertEquals(0, BigDecimal.valueOf(25).compareTo(balance.getLocked()));
        assertEquals(0, BigDecimal.valueOf(100).compareTo(balance.getTotal()));

        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertTrue(txs.get(0).getDescription().contains("UNLOCK"));
    }

    @Test
    @DisplayName("Given invalid or non-positive amount, When unlockBalance is called, Then BusinessException is thrown")
    void testUnlockBalance_InvalidAmount() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(205L, WalletType.SPOT, "USDT", true));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(wallet.getId(), null, "reason"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(wallet.getId(), BigDecimal.ZERO, "reason"));
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(-10), "reason"));
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When unlockBalance is called, Then ResourceNotFoundException is thrown")
    void testUnlockBalance_WalletNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.unlockBalance(99999L, BigDecimal.valueOf(10), "reason"));
    }

    @Test
    @DisplayName("Given inactive wallet, When unlockBalance is called, Then BusinessException is thrown")
    void testUnlockBalance_WalletNotActive() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(206L, WalletType.SPOT, "USDT", true));
        walletService.updateWalletStatus(wallet.getId(), WalletStatus.SUSPENDED);
        assertThrows(BusinessException.class, () -> walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(10), "reason"));
    }

    @Test
    @DisplayName("Given amount greater than locked balance, When unlockBalance is called, Then BusinessException is thrown")
    void testUnlockBalance_InsufficientLocked() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(207L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(207L, "USDT", BigDecimal.valueOf(100));
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(10), "Lock");

        assertThrows(BusinessException.class, () -> walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(25), "Unlock too much"));
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Double-Entry Ledger Transfer BDD Tests
    // ─────────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Given two active wallets with matching currency, When transfer is executed, Then double-entry balances and ledger records are created atomically")
    void testTransfer_SuccessDoubleEntry() {
        // Given: source wallet with 500 USD, destination wallet with 100 USD
        WalletResponse fromWallet = walletService.createWallet(new CreateWalletRequest(300L, WalletType.SPOT, "USD", true));
        walletService.addBalance(300L, "USD", BigDecimal.valueOf(500));

        WalletResponse toWallet = walletService.createWallet(new CreateWalletRequest(301L, WalletType.FUNDING, "USD", false));
        walletService.addBalance(301L, "USD", BigDecimal.valueOf(100));

        WalletTransferRequest transferReq = WalletTransferRequest.builder()
                .fromWalletId(fromWallet.getId())
                .toWalletId(toWallet.getId())
                .amount(BigDecimal.valueOf(250))
                .description("Funding bot pool")
                .build();

        // When: transfer is executed
        WalletTransferResponse response = walletService.transfer(transferReq);

        // Then: response details verified
        assertNotNull(response.getTransferUuid());
        assertEquals(fromWallet.getId(), response.getFromWalletId());
        assertEquals(toWallet.getId(), response.getToWalletId());
        assertEquals(0, BigDecimal.valueOf(250).compareTo(response.getAmount()));
        assertEquals("USD", response.getCurrency());
        assertEquals(TransactionStatus.COMPLETED, response.getStatus());

        // And balances correctly updated
        WalletBalanceResponse fromBal = walletService.getWalletBalance(fromWallet.getId());
        assertEquals(0, BigDecimal.valueOf(250).compareTo(fromBal.getAvailable()));

        WalletBalanceResponse toBal = walletService.getWalletBalance(toWallet.getId());
        assertEquals(0, BigDecimal.valueOf(350).compareTo(toBal.getAvailable()));

        // And double-entry records exist in transaction repository
        List<WalletTransactionResponse> fromTxs = walletService.getWalletTransactions(fromWallet.getId());
        assertEquals(TransactionType.TRANSFER_OUT, fromTxs.get(0).getTransactionType());
        assertEquals(0, BigDecimal.valueOf(-250).compareTo(fromTxs.get(0).getAmount()));

        List<WalletTransactionResponse> toTxs = walletService.getWalletTransactions(toWallet.getId());
        assertEquals(TransactionType.TRANSFER_IN, toTxs.get(0).getTransactionType());
        assertEquals(0, BigDecimal.valueOf(250).compareTo(toTxs.get(0).getAmount()));
    }

    @Test
    @DisplayName("Given same source and destination wallet ID, When transfer is called, Then BusinessException is thrown")
    void testTransfer_SameWalletRejection() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(302L, WalletType.SPOT, "BTC", true));
        WalletTransferRequest req = WalletTransferRequest.builder()
                .fromWalletId(wallet.getId())
                .toWalletId(wallet.getId())
                .amount(BigDecimal.valueOf(1))
                .build();

        assertThrows(BusinessException.class, () -> walletService.transfer(req));
    }

    @Test
    @DisplayName("Given invalid or non-positive transfer amount, When transfer is called, Then BusinessException is thrown")
    void testTransfer_ZeroOrNegativeAmount() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(303L, WalletType.SPOT, "BTC", true));
        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(303L, WalletType.FUTURES, "BTC", false));

        WalletTransferRequest reqNull = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(null).build();
        assertThrows(BusinessException.class, () -> walletService.transfer(reqNull));

        WalletTransferRequest reqZero = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.ZERO).build();
        assertThrows(BusinessException.class, () -> walletService.transfer(reqZero));

        WalletTransferRequest reqNeg = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.valueOf(-1)).build();
        assertThrows(BusinessException.class, () -> walletService.transfer(reqNeg));
    }

    @Test
    @DisplayName("Given non-existent source or destination wallet ID, When transfer is called, Then ResourceNotFoundException is thrown")
    void testTransfer_WalletNotFound() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(304L, WalletType.SPOT, "ETH", true));

        WalletTransferRequest reqFromMissing = WalletTransferRequest.builder()
                .fromWalletId(99999L).toWalletId(w1.getId()).amount(BigDecimal.ONE).build();
        assertThrows(ResourceNotFoundException.class, () -> walletService.transfer(reqFromMissing));

        WalletTransferRequest reqToMissing = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(99999L).amount(BigDecimal.ONE).build();
        assertThrows(ResourceNotFoundException.class, () -> walletService.transfer(reqToMissing));
    }

    @Test
    @DisplayName("Given inactive source or destination wallet, When transfer is called, Then BusinessException is thrown")
    void testTransfer_WalletNotActive() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(305L, WalletType.SPOT, "USDT", true));
        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(305L, WalletType.EARN, "USDT", false));

        walletService.updateWalletStatus(w1.getId(), WalletStatus.FROZEN);
        WalletTransferRequest reqFromFrozen = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.TEN).build();
        assertThrows(BusinessException.class, () -> walletService.transfer(reqFromFrozen));

        walletService.updateWalletStatus(w1.getId(), WalletStatus.ACTIVE);
        walletService.updateWalletStatus(w2.getId(), WalletStatus.CLOSED);
        WalletTransferRequest reqToClosed = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.TEN).build();
        assertThrows(BusinessException.class, () -> walletService.transfer(reqToClosed));
    }

    @Test
    @DisplayName("Given wallets with different currencies, When transfer is called, Then BusinessException is thrown")
    void testTransfer_CurrencyMismatch() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(306L, WalletType.SPOT, "BTC", true));
        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(306L, WalletType.SPOT, "ETH", false));

        WalletTransferRequest req = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.ONE).build();

        assertThrows(BusinessException.class, () -> walletService.transfer(req));
    }

    @Test
    @DisplayName("Given insufficient available balance in source wallet, When transfer is called, Then InsufficientBalanceException is thrown")
    void testTransfer_InsufficientBalance() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(307L, WalletType.SPOT, "USDC", true));
        walletService.addBalance(307L, "USDC", BigDecimal.valueOf(50));

        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(307L, WalletType.POOL, "USDC", false));

        WalletTransferRequest req = WalletTransferRequest.builder()
                .fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.valueOf(100)).build();

        assertThrows(InsufficientBalanceException.class, () -> walletService.transfer(req));
    }

    @Test
    @DisplayName("Given non-existent wallet ID, When getWalletTransactions is called, Then throws ResourceNotFoundException")
    void testGetWalletTransactions_NotFound() {
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletTransactions(99999L));
    }

    @Test
    @DisplayName("Given active wallet and null reason, When lockBalance is called, Then defaults description and locks balance")
    void testLockBalance_NullReasonDefaultDescription() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(208L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(208L, "USDT", BigDecimal.valueOf(50));
        WalletBalanceResponse balance = walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(10), null);
        assertEquals(0, BigDecimal.valueOf(10).compareTo(balance.getLocked()));
        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertEquals("LOCK: Funds locked", txs.get(0).getDescription());
    }

    @Test
    @DisplayName("Given active wallet and null reason, When unlockBalance is called, Then defaults description and unlocks balance")
    void testUnlockBalance_NullReasonDefaultDescription() {
        WalletResponse wallet = walletService.createWallet(new CreateWalletRequest(209L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(209L, "USDT", BigDecimal.valueOf(50));
        walletService.lockBalance(wallet.getId(), BigDecimal.valueOf(20), "locking");
        WalletBalanceResponse balance = walletService.unlockBalance(wallet.getId(), BigDecimal.valueOf(10), null);
        assertEquals(0, BigDecimal.valueOf(10).compareTo(balance.getLocked()));
        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertEquals("UNLOCK: Funds unlocked", txs.get(0).getDescription());
    }

    @Test
    @DisplayName("Given transfer request with null description, When transfer is executed, Then transfers without extra description")
    void testTransfer_NullDescription() {
        WalletResponse fromWallet = walletService.createWallet(new CreateWalletRequest(310L, WalletType.SPOT, "USD", true));
        walletService.addBalance(310L, "USD", BigDecimal.valueOf(100));

        WalletResponse toWallet = walletService.createWallet(new CreateWalletRequest(311L, WalletType.FUNDING, "USD", false));

        WalletTransferRequest transferReq = WalletTransferRequest.builder()
                .fromWalletId(fromWallet.getId())
                .toWalletId(toWallet.getId())
                .amount(BigDecimal.valueOf(25))
                .description(null)
                .build();

        WalletTransferResponse response = walletService.transfer(transferReq);
        assertEquals(TransactionStatus.COMPLETED, response.getStatus());

        List<WalletTransactionResponse> fromTxs = walletService.getWalletTransactions(fromWallet.getId());
        assertTrue(fromTxs.get(0).getDescription().startsWith("Transfer to wallet "));
        assertFalse(fromTxs.get(0).getDescription().contains(": "));
    }

    @Test
    @DisplayName("Given WalletBalanceEntity with various available and locked values, When getTotal is called, Then calculates correctly")
    void testWalletBalanceEntity_GetTotal() {
        WalletBalanceEntity b1 = WalletBalanceEntity.builder()
                .available(BigDecimal.valueOf(100))
                .locked(BigDecimal.valueOf(25))
                .build();
        assertEquals(0, BigDecimal.valueOf(125).compareTo(b1.getTotal()));

        WalletBalanceEntity b2 = WalletBalanceEntity.builder()
                .available(BigDecimal.valueOf(50))
                .locked(null)
                .build();
        assertEquals(0, BigDecimal.valueOf(50).compareTo(b2.getTotal()));

        WalletBalanceEntity b3 = WalletBalanceEntity.builder()
                .available(null)
                .locked(null)
                .build();
        assertEquals(0, BigDecimal.ZERO.compareTo(b3.getTotal()));
    }

    // =========================================================================
    // MULTI-COIN & USDT DEPOSIT BDD TESTS
    // =========================================================================

    @Test
    @DisplayName("Given valid GenerateDepositAddressRequest for USDT across multiple blockchains (TRC20, ERC20, BEP20, SOLANA), When generated, Then returns deterministic valid addresses and persists them")
    void testGenerateDepositAddress_UsdtMultiChain() {
        Long userId = 777L;

        // 1. USDT on TRC20
        WalletAddressResponse trcResp = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "TRC20", "My TRON USDT")
        );
        assertNotNull(trcResp);
        assertEquals("USDT", trcResp.currency());
        assertEquals("TRC20", trcResp.blockchain());
        assertTrue(trcResp.address().startsWith("T"));
        assertEquals(34, trcResp.address().length());
        assertNotNull(trcResp.addressTag());

        // 2. USDT on ERC20
        WalletAddressResponse ercResp = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "ERC20", null)
        );
        assertNotNull(ercResp);
        assertEquals("USDT", ercResp.currency());
        assertEquals("ERC20", ercResp.blockchain());
        assertTrue(ercResp.address().startsWith("0x"));
        assertEquals(42, ercResp.address().length());
        assertNull(ercResp.addressTag());

        // 3. USDT on Solana
        WalletAddressResponse solResp = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "SOLANA", "Solana SPL USDT")
        );
        assertNotNull(solResp);
        assertEquals("USDT", solResp.currency());
        assertEquals("SOLANA", solResp.blockchain());
        assertEquals(44, solResp.address().length());

        // 4. Calling again returns the existing address without regenerating
        WalletAddressResponse trcExisting = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "TRC20", "My TRON USDT")
        );
        assertEquals(trcResp.address(), trcExisting.address());
        assertEquals(trcResp.id(), trcExisting.id());
    }

    @Test
    @DisplayName("Given GenerateDepositAddressRequest for BTC, ETH, SOL, BNB, When generated, Then returns network-specific addresses")
    void testGenerateDepositAddress_MultiCoin() {
        Long userId = 888L;

        // BTC SegWit
        WalletAddressResponse btc = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "BTC", "BITCOIN", "BTC Vault")
        );
        assertTrue(btc.address().startsWith("bc1q"));

        // ETH
        WalletAddressResponse eth = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "ETH", "ETHEREUM", "ETH Vault")
        );
        assertTrue(eth.address().startsWith("0x"));

        // SOL
        WalletAddressResponse sol = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "SOL", "SOLANA", "SOL Vault")
        );
        assertEquals(44, sol.address().length());

        // BNB
        WalletAddressResponse bnb = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "BNB", "BSC", "BNB Vault")
        );
        assertTrue(bnb.address().startsWith("0x"));
    }

    @Test
    @DisplayName("Given invalid GenerateDepositAddressRequest, When validated, Then throws BusinessException")
    void testGenerateDepositAddress_Validation() {
        assertThrows(BusinessException.class, () ->
                walletService.generateDepositAddress(new GenerateDepositAddressRequest(null, "USDT", "TRC20", null)));
        assertThrows(BusinessException.class, () ->
                walletService.generateDepositAddress(new GenerateDepositAddressRequest(1L, null, "TRC20", null)));
        assertThrows(BusinessException.class, () ->
                walletService.generateDepositAddress(new GenerateDepositAddressRequest(1L, "USDT", "  ", null)));
    }

    @Test
    @DisplayName("Given user with generated addresses, When getDepositAddresses called, Then returns filtered or full list")
    void testGetDepositAddresses_FilteredAndFull() {
        Long userId = 999L;
        walletService.generateDepositAddress(new GenerateDepositAddressRequest(userId, "USDT", "TRC20", null));
        walletService.generateDepositAddress(new GenerateDepositAddressRequest(userId, "USDT", "ERC20", null));
        walletService.generateDepositAddress(new GenerateDepositAddressRequest(userId, "BTC", "BITCOIN", null));

        // Filtered by USDT
        List<WalletAddressResponse> usdtList = walletService.getDepositAddresses(userId, "USDT");
        assertEquals(2, usdtList.size());

        // Full list
        List<WalletAddressResponse> allList = walletService.getDepositAddresses(userId, null);
        assertEquals(3, allList.size());

        // Null userId throws
        assertThrows(BusinessException.class, () -> walletService.getDepositAddresses(null, null));
    }

    @Test
    @DisplayName("Given valid DepositFundsRequest for USDT TRC20, When depositFunds executed, Then balance is credited and transaction is recorded")
    void testDepositFunds_Success() {
        Long userId = 111L;
        BigDecimal amount = new BigDecimal("500.00");
        String txHash = "0x" + UUID.randomUUID().toString().replace("-", "");

        DepositFundsRequest request = new DepositFundsRequest(
                userId, "USDT", "TRC20", amount, txHash, "TFromAddress123456789", "TToVaultAddress12345678", "Trading deposit"
        );

        DepositFundsResponse response = walletService.depositFunds(request);

        assertNotNull(response);
        assertNotNull(response.depositId());
        assertEquals(userId, response.userId());
        assertEquals("USDT", response.currency());
        assertEquals("TRC20", response.blockchain());
        assertEquals(0, amount.compareTo(response.amount()));
        assertEquals(txHash, response.txHash());
        assertEquals(TransactionStatus.COMPLETED, response.status());
        assertEquals(0, amount.compareTo(response.availableBalance()));
        assertEquals(0, amount.compareTo(response.totalBalance()));

        // Double check wallet and balance in repository
        WalletEntity wallet = walletRepository.findByUserIdAndCurrency(userId, "USDT").orElseThrow();
        assertEquals(0, amount.compareTo(wallet.getBalance()));

        // Check transaction record
        List<WalletTransactionResponse> txs = walletService.getWalletTransactions(wallet.getId());
        assertEquals(1, txs.size());
        assertEquals(TransactionType.DEPOSIT, txs.get(0).getTransactionType());
        assertEquals(txHash, txs.get(0).getReferenceId());
    }

    @Test
    @DisplayName("Given duplicate deposit transaction hash, When depositFunds called again, Then throws DuplicateResourceException (replay protection)")
    void testDepositFunds_ReplayProtection() {
        Long userId = 222L;
        String txHash = "0xunique_deposit_hash_12345";
        DepositFundsRequest req = new DepositFundsRequest(
                userId, "USDT", "TRC20", new BigDecimal("100.00"), txHash, null, null, null
        );

        walletService.depositFunds(req);

        // Attempt replay
        assertThrows(DuplicateResourceException.class, () -> walletService.depositFunds(req));
    }

    @Test
    @DisplayName("Given deposit below minimum threshold, When depositFunds called, Then throws BusinessException")
    void testDepositFunds_BelowMinimum() {
        Long userId = 333L;
        // USDT minimum is 10.00
        DepositFundsRequest req = new DepositFundsRequest(
                userId, "USDT", "TRC20", new BigDecimal("5.00"), null, null, null, null
        );
        assertThrows(BusinessException.class, () -> walletService.depositFunds(req));

        // BTC minimum is 0.0001
        DepositFundsRequest reqBtc = new DepositFundsRequest(
                userId, "BTC", "BITCOIN", new BigDecimal("0.00001"), null, null, null, null
        );
        assertThrows(BusinessException.class, () -> walletService.depositFunds(reqBtc));
    }

    @Test
    @DisplayName("Given deposit with null/blank fields, When depositFunds called, Then throws BusinessException")
    void testDepositFunds_ValidationFailures() {
        assertThrows(BusinessException.class, () ->
                walletService.depositFunds(new DepositFundsRequest(null, "USDT", "TRC20", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () ->
                walletService.depositFunds(new DepositFundsRequest(1L, "  ", "TRC20", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () ->
                walletService.depositFunds(new DepositFundsRequest(1L, "USDT", "  ", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () ->
                walletService.depositFunds(new DepositFundsRequest(1L, "USDT", "TRC20", null, null, null, null, null)));
        assertThrows(BusinessException.class, () ->
                walletService.depositFunds(new DepositFundsRequest(1L, "USDT", "TRC20", BigDecimal.ZERO, null, null, null, null)));
    }

    @Test
    @DisplayName("Given inactive target wallet, When depositFunds called, Then throws BusinessException")
    void testDepositFunds_InactiveWallet() {
        Long userId = 444L;
        WalletResponse w = walletService.createWallet(new CreateWalletRequest(userId, WalletType.SPOT, "USDT", true));
        walletService.updateWalletStatus(w.getId(), WalletStatus.SUSPENDED);

        DepositFundsRequest req = new DepositFundsRequest(
                userId, "USDT", "TRC20", new BigDecimal("50.00"), null, null, null, null
        );
        assertThrows(BusinessException.class, () -> walletService.depositFunds(req));
    }

    @Test
    @DisplayName("Given user with multiple coin balances, When getPortfolioSummary called, Then returns accurate aggregated USD valuation and breakdown")
    void testGetPortfolioSummary() {
        Long userId = 555L;

        // Deposit USDT
        walletService.depositFunds(new DepositFundsRequest(userId, "USDT", "TRC20", new BigDecimal("10000.00"), null, null, null, null));
        // Deposit BTC
        walletService.depositFunds(new DepositFundsRequest(userId, "BTC", "BITCOIN", new BigDecimal("1.00"), null, null, null, null));
        // Deposit ETH
        walletService.depositFunds(new DepositFundsRequest(userId, "ETH", "ETHEREUM", new BigDecimal("10.00"), null, null, null, null));

        PortfolioSummaryResponse summary = walletService.getPortfolioSummary(userId);

        assertNotNull(summary);
        assertEquals(userId, summary.userId());
        assertTrue(summary.totalEquityUsd().compareTo(new BigDecimal("100000.00")) > 0);
        assertEquals(3, summary.assets().size());

        for (PortfolioAssetSummaryDto asset : summary.assets()) {
            assertTrue(asset.total().compareTo(BigDecimal.ZERO) > 0);
            assertTrue(asset.usdValue().compareTo(BigDecimal.ZERO) > 0);
            assertTrue(asset.percentageOfPortfolio().compareTo(BigDecimal.ZERO) > 0);
        }

        // Empty portfolio for new user
        PortfolioSummaryResponse emptySummary = walletService.getPortfolioSummary(999999L);
        assertNotNull(emptySummary);
        assertEquals(0, BigDecimal.ZERO.compareTo(emptySummary.totalEquityUsd()));
        assertTrue(emptySummary.assets().isEmpty());

        // Null user throws
        assertThrows(BusinessException.class, () -> walletService.getPortfolioSummary(null));
    }
}
