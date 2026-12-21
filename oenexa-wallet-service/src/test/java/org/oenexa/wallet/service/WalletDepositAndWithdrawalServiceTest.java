package org.oenexa.wallet.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
import org.oenexa.wallet.kafka.FakeWalletEventPublisher;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.oenexa.wallet.service.helper.WalletAssetPolicyHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Wallet Multi-Chain Deposits, Addresses & Withdrawals BDD Test Suite")
class WalletDepositAndWithdrawalServiceTest {

    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletBalanceRepository walletBalanceRepository;
    @Autowired private WalletTransactionRepository walletTransactionRepository;
    @Autowired private WalletAddressRepository walletAddressRepository;
    @Autowired private WalletService walletService;

    @Test
    @DisplayName("Given multi-chain address generation and queries, When invoked, Then return deterministic addresses and filter correctly")
    void testAddressGenerationAndQuery() {
        Long userId = 777L;
        WalletAddressResponse trc = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "TRC20", "My TRON USDT"));
        WalletAddressResponse trcExisting = walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "USDT", "TRC20", null));
        walletService.generateDepositAddress(new GenerateDepositAddressRequest(userId, "USDT", "ERC20", " "));
        walletService.generateDepositAddress(new GenerateDepositAddressRequest(userId, "BTC", "BITCOIN", null));

        assertEquals(trc.id(), trcExisting.id());
        assertEquals(2, walletService.getDepositAddresses(userId, "USDT").size());
        assertEquals(3, walletService.getDepositAddresses(userId, null).size());
        assertEquals(3, walletService.getDepositAddresses(userId, "  ").size());

        assertThrows(BusinessException.class, () -> walletService.getDepositAddresses(null, null));
        assertThrows(BusinessException.class, () -> walletService.generateDepositAddress(new GenerateDepositAddressRequest(null, "USDT", "TRC20", null)));
        assertThrows(BusinessException.class, () -> walletService.generateDepositAddress(new GenerateDepositAddressRequest(1L, null, "TRC20", null)));
        assertThrows(BusinessException.class, () -> walletService.generateDepositAddress(new GenerateDepositAddressRequest(1L, "USDT", " ", null)));
    }

    @Test
    @DisplayName("Given an unverified ONXC address, When native address generation, deposits, or withdrawals are requested, Then every financial operation fails closed")
    void rejectsUnverifiedNativeOnxcOperations() {
        // Given
        Long userId = 778L;
        String nativeAddress = "0x" + "a".repeat(64);

        // When / Then
        assertThrows(BusinessException.class, () -> walletService.generateDepositAddress(
                new GenerateDepositAddressRequest(userId, "ONXC", "OENEXA", null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(
                new DepositFundsRequest(userId, "ONXC", "OENEXA", BigDecimal.ONE,
                        "0xnative-deposit", "external", nativeAddress, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(
                new WithdrawFundsRequest(userId, "ONXC", "OENEXA", BigDecimal.ONE,
                        nativeAddress, null, null)));
    }

    @Test
    @DisplayName("Given an optional address repository and a fee-equal withdrawal policy, When wallet operations execute, Then address persistence is optional and fee boundaries are enforced")
    void handlesOptionalAddressPersistenceAndFeeEqualWithdrawals() {
        // Given
        Long userId = 779L;
        WalletService noAddressRepositoryService = new WalletService(
                walletRepository, walletBalanceRepository, walletTransactionRepository, null, null);
        WalletAssetPolicyHelper feeEqualPolicy = new WalletAssetPolicyHelper() {
            @Override
            public NetworkFeeDto resolveFeeSchedule(String currency, String blockchain) {
                return new NetworkFeeDto(currency, blockchain, blockchain, BigDecimal.ONE, BigDecimal.ONE, 12, false);
            }
        };
        WalletDepositAndWithdrawalService feeEqualService = new WalletDepositAndWithdrawalService(
                walletRepository, walletBalanceRepository, walletTransactionRepository, walletAddressRepository, null, feeEqualPolicy);
        walletService.depositFunds(new DepositFundsRequest(
                userId, "USDT", "TRC20", new BigDecimal("100.00"), null, null, null, null));

        // When / Then
        assertDoesNotThrow(() -> noAddressRepositoryService.depositFunds(new DepositFundsRequest(
                780L, "USDT", "TRC20", new BigDecimal("100.00"), null, null, null, null)));
        assertThrows(BusinessException.class, () -> feeEqualService.withdrawFunds(new WithdrawFundsRequest(
                userId, "USDT", "TRC20", BigDecimal.ONE,
                "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
    }

    @Test
    @DisplayName("Given deposits across assets, When deposited or replayed, Then credit balance and reject invalid/duplicate deposits")
    void testDepositFunds_LifecycleAndValidations() {
        Long userId = 111L;
        String txHash = "0x" + UUID.randomUUID().toString().replace("-", "");
        DepositFundsResponse res = walletService.depositFunds(new DepositFundsRequest(
                userId, "USDT", "TRC20", new BigDecimal("500.00"), txHash, "TFrom\"Escaped", "TToVault", "Trading deposit"));
        assertEquals(TransactionStatus.COMPLETED, res.status());

        assertThrows(DuplicateResourceException.class, () -> walletService.depositFunds(
                new DepositFundsRequest(userId, "USDT", "TRC20", new BigDecimal("100.00"), txHash, null, null, null)));

        // Different currencies to exercise minimum thresholds
        walletService.depositFunds(new DepositFundsRequest(userId, "USDC", "ETHEREUM", new BigDecimal("10.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "SOL", "SOLANA", new BigDecimal("1.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "BNB", "BSC", new BigDecimal("1.00"), null, null, null, null));

        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(userId, "USDT", "TRC20", new BigDecimal("5.00"), null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(userId, "BTC", "BITCOIN", new BigDecimal("0.00001"), null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(userId, "ETH", "ETHEREUM", new BigDecimal("0.001"), null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(userId, "SOL", "SOLANA", new BigDecimal("0.01"), null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(userId, "BNB", "BSC", new BigDecimal("0.001"), null, null, null, null)));

        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(null, "USDT", "TRC20", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(1L, " ", "TRC20", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(1L, "USDT", " ", BigDecimal.TEN, null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(1L, "USDT", "TRC20", null, null, null, null, null)));
        assertThrows(BusinessException.class, () -> walletService.depositFunds(new DepositFundsRequest(1L, "USDT", "TRC20", BigDecimal.ZERO, null, null, null, null)));

        WalletResponse frozen = walletService.createWallet(new CreateWalletRequest(444L, WalletType.SPOT, "USDT", true));
        walletService.updateWalletStatus(frozen.getId(), WalletStatus.SUSPENDED);
        assertThrows(BusinessException.class, () -> walletService.depositFunds(
                new DepositFundsRequest(444L, "USDT", "TRC20", new BigDecimal("50.00"), null, null, null, null)));
    }

    @Test
    @DisplayName("Given withdrawals across BTC/ETH/SOL/USDT/DOGE and error cases, When withdrawFunds runs, Then enforce validations and fees")
    void testWithdrawFunds_SuccessAndValidations() {
        walletService.depositFunds(new DepositFundsRequest(701L, "USDT", "TRC20", new BigDecimal("500.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(701L, "BTC", "BITCOIN", new BigDecimal("0.05"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(701L, "ETH", "ETHEREUM", new BigDecimal("2.0"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(701L, "SOL", "SOLANA", new BigDecimal("10.0"), null, null, null, null));

        WithdrawFundsResponse trcW = walletService.withdrawFunds(new WithdrawFundsRequest(
                701L, "USDT", "TRC20", new BigDecimal("100.00"), "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", "123456", "Profit"));
        assertEquals(0, new BigDecimal("99.00").compareTo(trcW.netAmount()));
        assertEquals(0, new BigDecimal("0.0098").compareTo(walletService.withdrawFunds(
                new WithdrawFundsRequest(701L, "BTC", "BITCOIN", new BigDecimal("0.01"), "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq", null, null)).netAmount()));
        assertEquals(0, new BigDecimal("0.4975").compareTo(walletService.withdrawFunds(
                new WithdrawFundsRequest(701L, "ETH", "ETHEREUM", new BigDecimal("0.5"), "0x71C8451C3D43314432857511783142693953E3D1", null, null)).netAmount()));
        assertEquals(0, new BigDecimal("1.992").compareTo(walletService.withdrawFunds(
                new WithdrawFundsRequest(701L, "SOL", "SOLANA", new BigDecimal("2.0"), "4Nd1mBQvMJqJkWsNu6pT59s33uG1L5rK39mN7xY1a8B2", null, null)).netAmount()));

        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(null));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(null, "USDT", "TRC20", BigDecimal.TEN, "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(1L, " ", "TRC20", BigDecimal.TEN, "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(1L, "USDT", " ", BigDecimal.TEN, "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(1L, "USDT", "TRC20", null, "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(1L, "USDT", "TRC20", BigDecimal.ZERO, "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(1L, "USDT", "TRC20", BigDecimal.TEN, " ", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(701L, "USDT", "TRC20", new BigDecimal("50.00"), "0xbad", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(701L, "USDT", "TRC20", new BigDecimal("5.00"), "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(701L, "USDT", "TRC20", new BigDecimal("500.00"), "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
        assertThrows(ResourceNotFoundException.class, () -> walletService.withdrawFunds(new WithdrawFundsRequest(701L, "XRP", "RIPPLE", BigDecimal.TEN, "rHb9CJAWyB4rj91VRWn96DkukG4bwdtyTh", null, null)));

        // Test fallback wallet type and inactive wallet
        WalletResponse marginOnly = walletService.createWallet(new CreateWalletRequest(790L, WalletType.MARGIN, "USDT", false));
        walletService.updateWalletStatus(marginOnly.getId(), WalletStatus.FROZEN);
        assertThrows(BusinessException.class, () -> walletService.withdrawFunds(
                new WithdrawFundsRequest(790L, "USDT", "TRC20", new BigDecimal("50.00"), "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null)));
    }

    @Test
    @DisplayName("Given isolated WalletService with optional dependencies null or present, When fee and event operations run, Then behave deterministically")
    void testFeesAndIsolatedPublisher() {
        assertFalse(walletService.getWithdrawalFees("USDT").isEmpty());
        assertEquals(walletService.getWithdrawalFees(null).size(), walletService.getWithdrawalFees(" ").size());

        WalletService noAddrService = new WalletService(walletRepository, walletBalanceRepository, walletTransactionRepository, null, null);
        assertTrue(noAddrService.getDepositAddresses(1L, null).isEmpty());

        FakeWalletEventPublisher fakePublisher = new FakeWalletEventPublisher();
        WalletService isolated = new WalletService(walletRepository, walletBalanceRepository, walletTransactionRepository, walletAddressRepository, fakePublisher);
        isolated.generateDepositAddress(new GenerateDepositAddressRequest(888L, "USDT", "TRC20", null));
        isolated.depositFunds(new DepositFundsRequest(888L, "USDT", "TRC20", new BigDecimal("100.00"), null, null, null, null));
        isolated.withdrawFunds(new WithdrawFundsRequest(888L, "USDT", "TRC20", new BigDecimal("25.00"), "TNDpEeVqC2p4hSjD5rZ8tKv9wL3mN7xY1a", null, null));
        assertEquals(3, fakePublisher.getPublishedEvents().size());
        fakePublisher.clear();
        assertEquals(0, fakePublisher.getPublishedEvents().size());
    }
}
