package org.oenexa.wallet.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {
    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;

    public WalletService(WalletRepository walletRepository, WalletBalanceRepository walletBalanceRepository) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
    }

    public List<WalletEntity> getWallets(Long userId) {
        return walletRepository.findByUserId(userId);
    }

    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        String currency = request.getCurrency().trim().toUpperCase();
        
        walletRepository.findByUserIdAndWalletTypeAndCurrency(request.getUserId(), request.getWalletType(), currency)
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "Wallet already exists for user " + request.getUserId() +
                                    " with type " + request.getWalletType() +
                                    " and currency " + currency);
                });

        LocalDateTime now = LocalDateTime.now();
        WalletEntity wallet = WalletEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .userId(request.getUserId())
                .walletType(request.getWalletType())
                .currency(currency)
                .status(WalletStatus.ACTIVE)
                .isDefault(Boolean.TRUE.equals(request.getIsDefault()))
                .balance(BigDecimal.ZERO)
                .lockedBalance(BigDecimal.ZERO)
                .createdAt(now)
                .updatedAt(now)
                .build();

        WalletEntity savedWallet = walletRepository.save(wallet);

        WalletBalanceEntity balance = WalletBalanceEntity.builder()
                .walletId(savedWallet.getId())
                .available(BigDecimal.ZERO)
                .locked(BigDecimal.ZERO)
                .lastUpdated(now)
                .build();

        WalletBalanceEntity savedBalance = walletBalanceRepository.save(balance);

        return toResponse(savedWallet, savedBalance);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletById(Long id) {
        WalletEntity wallet = walletRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", id));
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        return toResponse(wallet, balance);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletByUuid(String uuid) {
        WalletEntity wallet = walletRepository.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "uuid", uuid));
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        return toResponse(wallet, balance);
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> getUserWallets(Long userId, WalletType walletType) {
        List<WalletEntity> wallets;
        if (walletType != null) {
            wallets = walletRepository.findByUserIdAndWalletType(userId, walletType);
        } else {
            wallets = walletRepository.findByUserId(userId);
        }

        return wallets.stream()
                .map(w -> toResponse(w, getOrInitBalance(w.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public WalletBalanceResponse getWalletBalance(Long walletId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        WalletBalanceEntity balance = getOrInitBalance(walletId);

        return WalletBalanceResponse.builder()
                .walletId(wallet.getId())
                .uuid(wallet.getUuid())
                .userId(wallet.getUserId())
                .walletType(wallet.getWalletType())
                .currency(wallet.getCurrency())
                .available(balance.getAvailable())
                .locked(balance.getLocked())
                .total(balance.getTotal())
                .lastUpdated(balance.getLastUpdated())
                .build();
    }

    @Transactional
    public WalletResponse updateWalletStatus(Long walletId, WalletStatus status) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));

        wallet.setStatus(status);
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity updatedWallet = walletRepository.save(wallet);

        WalletBalanceEntity balance = getOrInitBalance(walletId);
        return toResponse(updatedWallet, balance);
    }

    @Transactional
    public void addBalance(Long userId, String currency, BigDecimal amount) {
        String curr = currency.trim().toUpperCase();
        WalletEntity wallet = walletRepository.findByUserIdAndCurrency(userId, curr)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    WalletEntity w = new WalletEntity();
                    w.setUuid(UUID.randomUUID().toString());
                    w.setUserId(userId);
                    w.setCurrency(curr);
                    w.setWalletType(WalletType.SPOT);
                    w.setStatus(WalletStatus.ACTIVE);
                    w.setIsDefault(true);
                    w.setBalance(BigDecimal.ZERO);
                    w.setLockedBalance(BigDecimal.ZERO);
                    w.setCreatedAt(now);
                    w.setUpdatedAt(now);
                    return w;
                });

        wallet.setBalance(wallet.getBalance().add(amount));
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity saved = walletRepository.save(wallet);

        WalletBalanceEntity balance = getOrInitBalance(saved.getId());
        balance.setAvailable(balance.getAvailable().add(amount));
        balance.setLastUpdated(LocalDateTime.now());
        walletBalanceRepository.save(balance);
    }

    private WalletBalanceEntity getOrInitBalance(Long walletId) {
        return walletBalanceRepository.findByWalletId(walletId)
                .orElseGet(() -> {
                    WalletBalanceEntity newBal = WalletBalanceEntity.builder()
                            .walletId(walletId)
                            .available(BigDecimal.ZERO)
                            .locked(BigDecimal.ZERO)
                            .lastUpdated(LocalDateTime.now())
                            .build();
                    return walletBalanceRepository.save(newBal);
                });
    }

    private WalletResponse toResponse(WalletEntity wallet, WalletBalanceEntity balance) {
        return WalletResponse.builder()
                .id(wallet.getId())
                .uuid(wallet.getUuid())
                .userId(wallet.getUserId())
                .walletType(wallet.getWalletType())
                .currency(wallet.getCurrency())
                .balance(balance.getAvailable())
                .lockedBalance(balance.getLocked())
                .totalBalance(balance.getTotal())
                .status(wallet.getStatus())
                .isDefault(wallet.getIsDefault())
                .createdAt(wallet.getCreatedAt())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }
}
