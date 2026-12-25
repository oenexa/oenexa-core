package org.oenexa.monitoring.service;

import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.security.custody.Bip32HdKeyEngine;
import org.oenexa.security.custody.CustodyKeyVaultSpi;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.MlKemCustodyKeyVault;
import org.oenexa.security.custody.RealMultiChainAddressDeriver;
import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Locale;

/**
 * Phase INT-3: Watch-Only Multi-Chain Deposit Address Provisioning & Monitoring Bridge.
 *
 * <p>Derives real, spendable deposit addresses (EIP-55 EVM, BIP-173 Bitcoin Bech32, Tron Base58Check,
 * Solana RFC 8032 Ed25519 Base58) inside {@link CustodyKeyVaultSpi#deriveAndExecute}, zeroizes
 * private key material immediately, and registers the watch-only address with
 * {@link MonitoredAddressRepository}.</p>
 */
@Service
public class CustodyWatchAddressService {
    private static final Logger log = LoggerFactory.getLogger(CustodyWatchAddressService.class);

    private final MonitoredAddressRepository monitoredAddressRepository;
    private final CustodyKeyVaultSpi keyVault;
    private final SealedSeedEnvelope masterSeedEnvelope;
    private final boolean bitcoinTestnet;
    private final int depositAccountIndex;

    @Autowired
    public CustodyWatchAddressService(
            MonitoredAddressRepository monitoredAddressRepository,
            @Value("${oenexa.custody.bitcoin.testnet:${CUSTODY_BTC_TESTNET:true}}") boolean bitcoinTestnet,
            @Value("${oenexa.custody.key-id:${CUSTODY_KEY_ID:oenexa-deposit-watch-master}}") String keyId,
            @Value("${oenexa.custody.deposit-account:${CUSTODY_DEPOSIT_ACCOUNT:0}}") int depositAccountIndex
    ) {
        this.monitoredAddressRepository = monitoredAddressRepository;
        this.bitcoinTestnet = bitcoinTestnet;
        this.depositAccountIndex = depositAccountIndex;

        MlKemCustodyKeyVault localVault = new MlKemCustodyKeyVault();
        localVault.registerKey(keyId);
        byte[] seed = Bip32HdKeyEngine.generateRandomSeed();
        try {
            this.masterSeedEnvelope = localVault.sealMasterSeed(keyId, seed);
        } finally {
            Arrays.fill(seed, (byte) 0);
        }
        this.keyVault = localVault;
    }

    public CustodyWatchAddressService(
            MonitoredAddressRepository monitoredAddressRepository,
            CustodyKeyVaultSpi keyVault,
            SealedSeedEnvelope masterSeedEnvelope,
            boolean bitcoinTestnet,
            int depositAccountIndex
    ) {
        this.monitoredAddressRepository = monitoredAddressRepository;
        this.keyVault = keyVault;
        this.masterSeedEnvelope = masterSeedEnvelope;
        this.bitcoinTestnet = bitcoinTestnet;
        this.depositAccountIndex = depositAccountIndex;
    }

    /**
     * Deterministically derives a real deposit address for {@code (blockchain, addressIndex)} and
     * idempotently registers it as a watch-only monitored address for {@code userId}.
     */
    @Transactional
    public MonitoredAddressEntity provisionAndMonitorDepositAddress(
            Long userId,
            Long walletId,
            String blockchain,
            String currency,
            int addressIndex
    ) {
        if (userId == null || blockchain == null || blockchain.isBlank() || currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("userId, blockchain, and currency are required");
        }
        if (addressIndex < 0) {
            throw new IllegalArgumentException("addressIndex must be non-negative");
        }

        String normalizedChain = blockchain.trim().toUpperCase(Locale.ROOT);
        String normalizedCurrency = currency.trim().toUpperCase(Locale.ROOT);
        if (NativeSettlementPolicy.isHeld(normalizedCurrency, normalizedChain)) {
            log.warn("event=PQC_NATIVE_DEPOSIT_REJECTED stage=provision");
            throw new IllegalArgumentException("Native ONXC address provisioning is unavailable");
        }
        CustodyNetwork network = CustodyNetwork.resolve(normalizedChain);

        String derivedAddress = keyVault.deriveAndExecute(
                masterSeedEnvelope,
                network.coinType,
                depositAccountIndex,
                addressIndex,
                childKey -> {
                    byte[] priv = childKey.privateKeyCopy();
                    try {
                        return network.deriveAddress(priv, bitcoinTestnet);
                    } finally {
                        Arrays.fill(priv, (byte) 0);
                    }
                }
        );

        return monitoredAddressRepository
                .findByBlockchainIgnoreCaseAndAddressIgnoreCase(normalizedChain, derivedAddress)
                .orElseGet(() -> monitoredAddressRepository.save(MonitoredAddressEntity.builder()
                        .userId(userId)
                        .walletId(walletId)
                        .blockchain(normalizedChain)
                        .currency(normalizedCurrency)
                        .address(derivedAddress)
                        .isActive(true)
                        .build()));
    }

    private enum CustodyNetwork {
        BITCOIN(Bip32HdKeyEngine.COIN_TYPE_BITCOIN) {
            @Override
            String deriveAddress(byte[] privateKey32, boolean bitcoinTestnet) {
                return RealMultiChainAddressDeriver.deriveBitcoinBech32Address(privateKey32, bitcoinTestnet);
            }
        },
        TRON(Bip32HdKeyEngine.COIN_TYPE_TRON) {
            @Override
            String deriveAddress(byte[] privateKey32, boolean bitcoinTestnet) {
                return RealMultiChainAddressDeriver.deriveTronAddress(privateKey32);
            }
        },
        SOLANA(Bip32HdKeyEngine.COIN_TYPE_SOLANA) {
            @Override
            String deriveAddress(byte[] privateKey32, boolean bitcoinTestnet) {
                return RealMultiChainAddressDeriver.deriveSolanaAddress(privateKey32);
            }
        },
        EVM(Bip32HdKeyEngine.COIN_TYPE_ETHEREUM) {
            @Override
            String deriveAddress(byte[] privateKey32, boolean bitcoinTestnet) {
                return RealMultiChainAddressDeriver.deriveEvmAddress(privateKey32);
            }
        };

        final int coinType;

        CustodyNetwork(int coinType) {
            this.coinType = coinType;
        }

        abstract String deriveAddress(byte[] privateKey32, boolean bitcoinTestnet);

        static CustodyNetwork resolve(String chain) {
            return switch (chain) {
                case "BITCOIN", "BTC" -> BITCOIN;
                case "TRON", "TRC20" -> TRON;
                case "SOLANA", "SOL" -> SOLANA;
                case "ETHEREUM", "ERC20", "SEPOLIA", "POLYGON", "BSC", "AVALANCHE" -> EVM;
                default -> throw new IllegalArgumentException("Unsupported custody blockchain: " + chain);
            };
        }
    }
}
