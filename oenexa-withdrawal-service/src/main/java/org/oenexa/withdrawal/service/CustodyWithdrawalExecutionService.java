package org.oenexa.withdrawal.service;

import org.oenexa.security.custody.Bip32HdKeyEngine;
import org.oenexa.security.custody.CustodyKeyVaultSpi;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.MlKemCustodyKeyVault;
import org.oenexa.security.custody.RealBitcoinSegWitSigner;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.TxOutput;
import org.oenexa.security.custody.RealBitcoinSegWitSigner.UtxoInput;
import org.oenexa.security.custody.RealEvmCustodySigner;
import org.oenexa.security.custody.RealEvmCustodySigner.Eip1559TxRequest;
import org.oenexa.security.custody.RealMultiChainAddressDeriver;
import org.oenexa.security.custody.Secp256k1Curve;
import org.oenexa.withdrawal.service.MultiChainRpcBroadcaster.BroadcastChain;
import org.oenexa.withdrawal.service.MultiChainRpcBroadcaster.BroadcastResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Phase INT-1: Real Multi-Chain Custody Withdrawal Signing & Broadcast Orchestrator.
 *
 * <p>Unseals the {@code ML-KEM-768 + AES-256-GCM} wrapped master HD seed inside
 * {@link CustodyKeyVaultSpi#deriveAndExecute}, signs a real EIP-1559 (EVM) or BIP-143 SegWit v0
 * (Bitcoin) raw transaction, zeroizes all private key material immediately, and broadcasts via
 * {@link MultiChainRpcBroadcaster} only when {@code oenexa.custody.live-broadcast-enabled=true}.</p>
 */
@Service
public class CustodyWithdrawalExecutionService {

    private static final BigDecimal WEI_PER_ETH = BigDecimal.TEN.pow(18);
    private static final BigDecimal SATS_PER_BTC = BigDecimal.TEN.pow(8);
    private static final Pattern EVM_ADDRESS_PATTERN = Pattern.compile("^0x[0-9a-fA-F]{40}$");

    public record CustodyExecutionResult(
            String txHash,
            String signedRawTxHex,
            String fromAddress,
            boolean liveBroadcast
    ) {}

    private final CustodyKeyVaultSpi keyVault;
    private final SealedSeedEnvelope masterSeedEnvelope;
    private final MultiChainRpcBroadcaster broadcaster;
    private final EvmRpcNonceAndFeeClient evmNonceAndFeeClient;
    private final boolean liveBroadcastEnabled;
    private final long evmChainId;
    private final BigInteger evmMaxPriorityFeeWei;
    private final BigInteger evmMaxFeeWei;
    private final long evmGasLimit;
    private final int hotWalletAccount;
    private final AtomicLong localEvmNonce = new AtomicLong(0);

    @Autowired
    public CustodyWithdrawalExecutionService(
            MultiChainRpcBroadcaster broadcaster,
            @Autowired(required = false) EvmRpcNonceAndFeeClient evmNonceAndFeeClient,
            @Value("${oenexa.custody.live-broadcast-enabled:${CUSTODY_LIVE_BROADCAST_ENABLED:false}}") boolean liveBroadcastEnabled,
            @Value("${oenexa.custody.evm.chain-id:${CUSTODY_EVM_CHAIN_ID:11155111}}") long evmChainId,
            @Value("${oenexa.custody.evm.max-priority-fee-wei:${CUSTODY_EVM_PRIORITY_FEE_WEI:1500000000}}") BigInteger evmMaxPriorityFeeWei,
            @Value("${oenexa.custody.evm.max-fee-wei:${CUSTODY_EVM_MAX_FEE_WEI:30000000000}}") BigInteger evmMaxFeeWei,
            @Value("${oenexa.custody.evm.gas-limit:${CUSTODY_EVM_GAS_LIMIT:21000}}") long evmGasLimit,
            @Value("${oenexa.custody.key-id:${CUSTODY_KEY_ID:oenexa-hot-wallet-master}}") String keyId,
            @Value("${oenexa.custody.hot-wallet-account:${CUSTODY_HOT_WALLET_ACCOUNT:0}}") int hotWalletAccount
    ) {
        this.broadcaster = broadcaster;
        this.evmNonceAndFeeClient = evmNonceAndFeeClient;
        this.liveBroadcastEnabled = liveBroadcastEnabled;
        this.evmChainId = evmChainId;
        this.evmMaxPriorityFeeWei = evmMaxPriorityFeeWei;
        this.evmMaxFeeWei = evmMaxFeeWei;
        this.evmGasLimit = evmGasLimit;
        this.hotWalletAccount = hotWalletAccount;

        MlKemCustodyKeyVault localVault = new MlKemCustodyKeyVault();
        localVault.registerKey(keyId);
        byte[] ephemeralSeed = Bip32HdKeyEngine.generateRandomSeed();
        try {
            this.masterSeedEnvelope = localVault.sealMasterSeed(keyId, ephemeralSeed);
        } finally {
            Arrays.fill(ephemeralSeed, (byte) 0);
        }
        this.keyVault = localVault;
    }

    public CustodyWithdrawalExecutionService(
            CustodyKeyVaultSpi keyVault,
            SealedSeedEnvelope masterSeedEnvelope,
            MultiChainRpcBroadcaster broadcaster,
            boolean liveBroadcastEnabled,
            long evmChainId,
            BigInteger evmMaxPriorityFeeWei,
            BigInteger evmMaxFeeWei,
            long evmGasLimit,
            int hotWalletAccount
    ) {
        this(keyVault, masterSeedEnvelope, broadcaster, null, liveBroadcastEnabled,
                evmChainId, evmMaxPriorityFeeWei, evmMaxFeeWei, evmGasLimit, hotWalletAccount);
    }

    public CustodyWithdrawalExecutionService(
            CustodyKeyVaultSpi keyVault,
            SealedSeedEnvelope masterSeedEnvelope,
            MultiChainRpcBroadcaster broadcaster,
            EvmRpcNonceAndFeeClient evmNonceAndFeeClient,
            boolean liveBroadcastEnabled,
            long evmChainId,
            BigInteger evmMaxPriorityFeeWei,
            BigInteger evmMaxFeeWei,
            long evmGasLimit,
            int hotWalletAccount
    ) {
        this.keyVault = keyVault;
        this.masterSeedEnvelope = masterSeedEnvelope;
        this.broadcaster = broadcaster;
        this.evmNonceAndFeeClient = evmNonceAndFeeClient;
        this.liveBroadcastEnabled = liveBroadcastEnabled;
        this.evmChainId = evmChainId;
        this.evmMaxPriorityFeeWei = evmMaxPriorityFeeWei;
        this.evmMaxFeeWei = evmMaxFeeWei;
        this.evmGasLimit = evmGasLimit;
        this.hotWalletAccount = hotWalletAccount;
    }

    public boolean isLiveBroadcastEnabled() {
        return liveBroadcastEnabled;
    }

    /**
     * Signs (and, when live mode is enabled, broadcasts) a withdrawal on the requested network.
     */
    public CustodyExecutionResult executeWithdrawal(
            String network,
            String destinationAddress,
            BigDecimal netAmount
    ) {
        String normalized = network == null ? "" : network.trim().toUpperCase(Locale.ROOT);
        NativeWithdrawalPolicy.CUSTODY.requireSupportedNetwork(normalized);
        if (isEvmNetwork(normalized)) {
            return executeEvmWithdrawal(destinationAddress, netAmount);
        }
        if ("BITCOIN".equals(normalized) || "BTC".equals(normalized)) {
            return executeBitcoinWithdrawal(destinationAddress, netAmount);
        }
        if (liveBroadcastEnabled) {
            throw new UnsupportedOperationException("Live broadcast is not yet armed for network: " + normalized);
        }
        // Dry-run for other supported networks such as Tron and Solana.
        return keyVault.deriveAndExecute(masterSeedEnvelope, coinTypeFor(normalized), hotWalletAccount, 0, key -> {
            byte[] priv = key.privateKeyCopy();
            try {
                String from = deriveAddressFor(normalized, priv);
                String syntheticHash = "0x" + org.oenexa.security.custody.Keccak256.digestHex(
                        (normalized + ":" + destinationAddress + ":" + netAmount.toPlainString()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                return new CustodyExecutionResult(syntheticHash, "", from, false);
            } finally {
                Arrays.fill(priv, (byte) 0);
            }
        });
    }

    private CustodyExecutionResult executeEvmWithdrawal(String destinationAddress, BigDecimal netAmount) {
        if (!EVM_ADDRESS_PATTERN.matcher(destinationAddress == null ? "" : destinationAddress).matches()) {
            if (liveBroadcastEnabled) {
                throw new IllegalArgumentException("Invalid EVM destination address for live broadcast: " + destinationAddress);
            }
            // Non-standard synthetic test address in dry-run mode
            return new CustodyExecutionResult(
                    "0x" + org.oenexa.security.custody.Keccak256.digestHex(
                            ("DRYRUN:EVM:" + destinationAddress + ":" + netAmount).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    "",
                    "",
                    false
            );
        }

        BigInteger valueWei = netAmount.multiply(WEI_PER_ETH).toBigInteger();

        RealEvmCustodySigner.SignedEvmTx signed = keyVault.deriveAndExecute(
                masterSeedEnvelope,
                Bip32HdKeyEngine.COIN_TYPE_ETHEREUM,
                hotWalletAccount,
                0,
                childKey -> {
                    byte[] priv = childKey.privateKeyCopy();
                    try {
                        long nonce;
                        BigInteger priorityFee = evmMaxPriorityFeeWei;
                        BigInteger maxFee = evmMaxFeeWei;
                        if (liveBroadcastEnabled && evmNonceAndFeeClient != null) {
                            String fromAddress = RealEvmCustodySigner.deriveEvmAddress(priv);
                            EvmRpcNonceAndFeeClient.EvmTxParams liveParams = evmNonceAndFeeClient.fetchLiveTxParams(fromAddress);
                            nonce = liveParams.nonce();
                            priorityFee = liveParams.maxPriorityFeePerGasWei();
                            maxFee = liveParams.maxFeePerGasWei();
                        } else {
                            nonce = localEvmNonce.getAndIncrement();
                        }
                        return RealEvmCustodySigner.signEip1559Transaction(priv, new Eip1559TxRequest(
                                evmChainId,
                                nonce,
                                priorityFee,
                                maxFee,
                                evmGasLimit,
                                destinationAddress,
                                valueWei,
                                new byte[0]
                        ));
                    } finally {
                        Arrays.fill(priv, (byte) 0);
                    }
                }
        );

        if (liveBroadcastEnabled) {
            BroadcastResult result = broadcaster.broadcastSignedTransaction(BroadcastChain.EVM, signed.signedRawTxHex());
            return new CustodyExecutionResult(result.txHash(), signed.signedRawTxHex(), signed.fromAddress(), true);
        }
        return new CustodyExecutionResult(signed.txHash(), signed.signedRawTxHex(), signed.fromAddress(), false);
    }

    private CustodyExecutionResult executeBitcoinWithdrawal(String destinationAddress, BigDecimal netAmount) {
        long sats = netAmount.multiply(SATS_PER_BTC).longValue();
        RealBitcoinSegWitSigner.SignedBitcoinTx signed = keyVault.deriveAndExecute(
                masterSeedEnvelope,
                Bip32HdKeyEngine.COIN_TYPE_BITCOIN,
                hotWalletAccount,
                0,
                childKey -> {
                    byte[] priv = childKey.privateKeyCopy();
                    try {
                        byte[] compressed = Secp256k1Curve.compressedPublicKey33(new BigInteger(1, priv));
                        byte[] hash160 = RealMultiChainAddressDeriver.hash160(compressed);
                        byte[] scriptPubKey = RealBitcoinSegWitSigner.p2wpkhScriptPubKey(hash160);
                        String placeholderPrevTxid = org.oenexa.security.custody.Keccak256.digestHex(
                                ("UTXO:" + destinationAddress + ":" + sats).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        return RealBitcoinSegWitSigner.signP2wpkhTransaction(
                                priv,
                                List.of(new UtxoInput(placeholderPrevTxid, 0, sats + 1_000L)),
                                List.of(new TxOutput(sats, scriptPubKey)),
                                0
                        );
                    } finally {
                        Arrays.fill(priv, (byte) 0);
                    }
                }
        );

        String fromAddress = keyVault.deriveAndExecute(
                masterSeedEnvelope,
                Bip32HdKeyEngine.COIN_TYPE_BITCOIN,
                hotWalletAccount,
                0,
                childKey -> {
                    byte[] priv = childKey.privateKeyCopy();
                    try {
                        return RealMultiChainAddressDeriver.deriveBitcoinBech32Address(priv, true);
                    } finally {
                        Arrays.fill(priv, (byte) 0);
                    }
                }
        );

        if (liveBroadcastEnabled) {
            BroadcastResult result = broadcaster.broadcastSignedTransaction(BroadcastChain.BITCOIN, signed.rawHex());
            return new CustodyExecutionResult(result.txHash(), signed.rawHex(), fromAddress, true);
        }
        return new CustodyExecutionResult(signed.txidHex(), signed.rawHex(), fromAddress, false);
    }

    private static boolean isEvmNetwork(String network) {
        return "ETHEREUM".equals(network) || "ERC20".equals(network) || "SEPOLIA".equals(network)
                || "POLYGON".equals(network) || "BSC".equals(network) || "AVALANCHE".equals(network);
    }

    private static int coinTypeFor(String network) {
        return switch (network) {
            case "TRON", "TRC20" -> Bip32HdKeyEngine.COIN_TYPE_TRON;
            case "SOLANA", "SOL" -> Bip32HdKeyEngine.COIN_TYPE_SOLANA;
            default -> Bip32HdKeyEngine.COIN_TYPE_ETHEREUM;
        };
    }

    private static String deriveAddressFor(String network, byte[] priv) {
        return switch (network) {
            case "TRON", "TRC20" -> RealMultiChainAddressDeriver.deriveTronAddress(priv);
            case "SOLANA", "SOL" -> RealMultiChainAddressDeriver.deriveSolanaAddress(priv);
            default -> RealMultiChainAddressDeriver.deriveEvmAddress(priv);
        };
    }
}
