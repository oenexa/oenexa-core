package org.oenexa.wallet.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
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
@DisplayName("Wallet Transfers & Portfolio Aggregation BDD Test Suite")
class WalletTransferAndPortfolioTest {

    @Autowired
    private WalletService walletService;

    @Test
    @DisplayName("Given two active wallets with matching currency, When transfer executes, Then create double-entry records")
    void testTransfer_SuccessAndNullDescription() {
        WalletResponse fromWallet = walletService.createWallet(new CreateWalletRequest(300L, WalletType.SPOT, "USD", true));
        walletService.addBalance(300L, "USD", BigDecimal.valueOf(500));
        WalletResponse toWallet = walletService.createWallet(new CreateWalletRequest(301L, WalletType.FUNDING, "USD", false));
        walletService.addBalance(301L, "USD", BigDecimal.valueOf(100));

        WalletTransferResponse resp = walletService.transfer(WalletTransferRequest.builder()
                .fromWalletId(fromWallet.getId()).toWalletId(toWallet.getId())
                .amount(BigDecimal.valueOf(250)).description("Funding bot pool").build());

        assertEquals(TransactionStatus.COMPLETED, resp.getStatus());
        assertEquals(0, BigDecimal.valueOf(250).compareTo(walletService.getWalletBalance(fromWallet.getId()).getAvailable()));
        assertEquals(0, BigDecimal.valueOf(350).compareTo(walletService.getWalletBalance(toWallet.getId()).getAvailable()));

        List<WalletTransactionResponse> fromTxs = walletService.getWalletTransactions(fromWallet.getId());
        assertEquals(TransactionType.TRANSFER_OUT, fromTxs.getFirst().getTransactionType());
        assertTrue(fromTxs.getFirst().getDescription().contains(": Funding bot pool"));
    }

    @Test
    @DisplayName("Given transfer request with null description, When transfer executes, Then omit description suffix")
    void testTransfer_NullDescription() {
        WalletResponse fromWallet = walletService.createWallet(new CreateWalletRequest(310L, WalletType.SPOT, "USD", true));
        walletService.addBalance(310L, "USD", BigDecimal.valueOf(100));
        WalletResponse toWallet = walletService.createWallet(new CreateWalletRequest(311L, WalletType.FUNDING, "USD", false));

        WalletTransferResponse noDescResp = walletService.transfer(WalletTransferRequest.builder()
                .fromWalletId(fromWallet.getId()).toWalletId(toWallet.getId())
                .amount(BigDecimal.valueOf(50)).description(null).build());

        assertEquals(TransactionStatus.COMPLETED, noDescResp.getStatus());
        List<WalletTransactionResponse> fromTxs = walletService.getWalletTransactions(fromWallet.getId());
        assertTrue(fromTxs.getFirst().getDescription().startsWith("Transfer to wallet "));
        assertFalse(fromTxs.getFirst().getDescription().contains(": "));
    }

    @Test
    @DisplayName("Given invalid transfer states (same wallet, amount <= 0, missing, inactive, mismatch, low balance), When transfer runs, Then throw")
    void testTransfer_ValidationsAndErrors() {
        WalletResponse w1 = walletService.createWallet(new CreateWalletRequest(305L, WalletType.SPOT, "USDT", true));
        walletService.addBalance(305L, "USDT", BigDecimal.valueOf(50));
        WalletResponse w2 = walletService.createWallet(new CreateWalletRequest(305L, WalletType.EARN, "USDT", false));
        WalletResponse wBtc = walletService.createWallet(new CreateWalletRequest(305L, WalletType.SPOT, "BTC", false));

        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w1.getId()).amount(BigDecimal.ONE).build()));
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(null).build()));
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.ZERO).build()));
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.valueOf(-1)).build()));
        assertThrows(ResourceNotFoundException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(99999L).toWalletId(w2.getId()).amount(BigDecimal.ONE).build()));
        assertThrows(ResourceNotFoundException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(99999L).amount(BigDecimal.ONE).build()));
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(wBtc.getId()).amount(BigDecimal.ONE).build()));
        assertThrows(InsufficientBalanceException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.valueOf(100)).build()));

        walletService.updateWalletStatus(w1.getId(), WalletStatus.FROZEN);
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.TEN).build()));
        walletService.updateWalletStatus(w1.getId(), WalletStatus.ACTIVE);
        walletService.updateWalletStatus(w2.getId(), WalletStatus.CLOSED);
        assertThrows(BusinessException.class, () -> walletService.transfer(
                WalletTransferRequest.builder().fromWalletId(w1.getId()).toWalletId(w2.getId()).amount(BigDecimal.TEN).build()));
        assertThrows(ResourceNotFoundException.class, () -> walletService.getWalletTransactions(99999L));
    }

    @Test
    @DisplayName("Given WalletBalanceEntity available and locked pairs, When getTotal runs, Then handle nulls cleanly")
    void testWalletBalanceEntity_GetTotal() {
        assertEquals(0, BigDecimal.valueOf(125).compareTo(
                WalletBalanceEntity.builder().available(BigDecimal.valueOf(100)).locked(BigDecimal.valueOf(25)).build().getTotal()));
        assertEquals(0, BigDecimal.valueOf(50).compareTo(
                WalletBalanceEntity.builder().available(BigDecimal.valueOf(50)).locked(null).build().getTotal()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                WalletBalanceEntity.builder().available(null).locked(null).build().getTotal()));
    }

    @Test
    @DisplayName("Given multi-coin holdings including SOL/BNB and zero-equity wallets, When getPortfolioSummary runs, Then compute USD valuations")
    void testGetPortfolioSummary() {
        Long userId = 555L;
        walletService.depositFunds(new DepositFundsRequest(userId, "USDT", "TRC20", new BigDecimal("1000.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "BTC", "BITCOIN", new BigDecimal("1.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "ETH", "ETHEREUM", new BigDecimal("2.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "SOL", "SOLANA", new BigDecimal("10.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "BNB", "BSC", new BigDecimal("1.00"), null, null, null, null));
        walletService.depositFunds(new DepositFundsRequest(userId, "DOGE", "DOGECOIN", new BigDecimal("5.00"), null, null, null, null));

        PortfolioSummaryResponse summary = walletService.getPortfolioSummary(userId);
        assertTrue(summary.totalEquityUsd().compareTo(new BigDecimal("75000.00")) > 0);
        assertEquals(6, summary.assets().size());

        // Zero balance wallet allocation (percentage == ZERO branch)
        walletService.createWallet(new CreateWalletRequest(556L, WalletType.SPOT, "USDT", true));
        PortfolioSummaryResponse zeroBalSummary = walletService.getPortfolioSummary(556L);
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroBalSummary.totalEquityUsd()));
        assertEquals(0, BigDecimal.ZERO.compareTo(zeroBalSummary.assets().getFirst().percentageOfPortfolio()));

        PortfolioSummaryResponse emptySummary = walletService.getPortfolioSummary(999999L);
        assertTrue(emptySummary.assets().isEmpty());
        assertThrows(BusinessException.class, () -> walletService.getPortfolioSummary(null));
    }
}
