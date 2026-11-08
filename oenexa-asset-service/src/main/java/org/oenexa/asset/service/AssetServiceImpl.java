package org.oenexa.asset.service;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.*;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetNetworkEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.oenexa.asset.entity.FeeScheduleEntity;
import org.oenexa.asset.exception.AssetNotFoundException;
import org.oenexa.asset.exception.DuplicateAssetException;
import org.oenexa.asset.exception.InvalidAssetOperationException;
import org.oenexa.asset.exception.NetworkNotFoundException;
import org.oenexa.asset.kafka.AssetEventPublisher;
import org.oenexa.asset.repository.AssetNetworkRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.repository.FeeScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssetServiceImpl implements AssetService {

    private final AssetRepository assetRepository;
    private final AssetNetworkRepository networkRepository;
    private final FeeScheduleRepository feeRepository;
    private final AssetEventPublisher eventPublisher;
    private final CoinMarketDataService marketDataService;

    @PostConstruct
    public void init() {
        if (assetRepository.count() == 0) {
            log.info("Asset repository is empty. Initializing default 15 premier cryptocurrency assets...");
            seedDefaultAssetsIfEmpty();
        }
    }

    @Override
    @Transactional
    public AssetResponse createAsset(CreateAssetRequest request) {
        String symbol = request.getSymbol().trim().toUpperCase();
        if (assetRepository.existsBySymbolIgnoreCase(symbol)) {
            throw new DuplicateAssetException("Asset with symbol " + symbol + " already exists");
        }

        AssetEntity asset = AssetEntity.builder()
                .symbol(symbol)
                .name(request.getName().trim())
                .decimals(request.getDecimals())
                .iconUrl(request.getIconUrl())
                .websiteUrl(request.getWebsiteUrl())
                .launchDate(request.getLaunchDate())
                .description(request.getDescription())
                .coingeckoId(request.getCoingeckoId())
                .depositStatus(AssetStatus.ENABLED)
                .withdrawalStatus(AssetStatus.ENABLED)
                .tradingStatus(AssetStatus.ENABLED)
                .minDeposit(request.getMinDeposit() != null ? request.getMinDeposit() : BigDecimal.ZERO)
                .minWithdrawal(request.getMinWithdrawal() != null ? request.getMinWithdrawal() : BigDecimal.ZERO)
                .maxWithdrawal24h(request.getMaxWithdrawal24h())
                .isBaseQuote(Boolean.TRUE.equals(request.getIsBaseQuote()))
                .build();

        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishAssetCreated(saved);
        log.info("Created new asset: {} ({})", saved.getSymbol(), saved.getName());

        return mapToAssetResponse(saved, List.of(), List.of());
    }

    @Override
    @Transactional
    public AssetNetworkResponse configureNetwork(String symbol, ConfigureNetworkRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        String blockchain = request.getBlockchain().trim().toUpperCase();

        AssetNetworkEntity network = networkRepository
                .findByAssetIdAndBlockchainIgnoreCase(asset.getId(), blockchain)
                .orElse(null);

        if (network == null) {
            network = AssetNetworkEntity.builder()
                    .assetId(asset.getId())
                    .blockchain(blockchain)
                    .networkName(request.getNetworkName().trim())
                    .contractAddress(request.getContractAddress())
                    .decimals(request.getDecimals())
                    .depositStatus(AssetStatus.ENABLED)
                    .withdrawalStatus(AssetStatus.ENABLED)
                    .minDeposit(request.getMinDeposit() != null ? request.getMinDeposit() : asset.getMinDeposit())
                    .minWithdrawal(request.getMinWithdrawal() != null ? request.getMinWithdrawal() : asset.getMinWithdrawal())
                    .withdrawalFee(request.getWithdrawalFee() != null ? request.getWithdrawalFee() : BigDecimal.ZERO)
                    .confirmationCount(request.getConfirmationCount() != null ? request.getConfirmationCount() : 12)
                    .memoRequired(Boolean.TRUE.equals(request.getMemoRequired()))
                    .gasLimit(request.getGasLimit() != null ? request.getGasLimit() : 21000L)
                    .build();
        } else {
            network.setNetworkName(request.getNetworkName().trim());
            network.setContractAddress(request.getContractAddress());
            network.setDecimals(request.getDecimals());
            if (request.getMinDeposit() != null) network.setMinDeposit(request.getMinDeposit());
            if (request.getMinWithdrawal() != null) network.setMinWithdrawal(request.getMinWithdrawal());
            if (request.getWithdrawalFee() != null) network.setWithdrawalFee(request.getWithdrawalFee());
            if (request.getConfirmationCount() != null) network.setConfirmationCount(request.getConfirmationCount());
            if (request.getMemoRequired() != null) network.setMemoRequired(request.getMemoRequired());
            if (request.getGasLimit() != null) network.setGasLimit(request.getGasLimit());
        }

        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishNetworkConfigured(saved, asset.getSymbol());
        log.info("Configured network {} for asset {}", blockchain, asset.getSymbol());

        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional
    public FeeScheduleResponse configureFees(String symbol, ConfigureFeesRequest request) {
        AssetEntity asset = findAssetOrThrow(symbol);
        String tier = request.getTier().trim().toUpperCase();

        FeeScheduleEntity fee = feeRepository
                .findByAssetIdAndNetworkIdAndTierIgnoreCase(asset.getId(), request.getNetworkId(), tier)
                .orElse(null);

        if (fee == null) {
            fee = FeeScheduleEntity.builder()
                    .assetId(asset.getId())
                    .networkId(request.getNetworkId())
                    .tier(tier)
                    .makerFeePercent(request.getMakerFeePercent() != null ? request.getMakerFeePercent() : BigDecimal.ZERO)
                    .takerFeePercent(request.getTakerFeePercent() != null ? request.getTakerFeePercent() : new BigDecimal("0.05"))
                    .fixedWithdrawalFee(request.getFixedWithdrawalFee() != null ? request.getFixedWithdrawalFee() : BigDecimal.ZERO)
                    .percentageWithdrawalFee(request.getPercentageWithdrawalFee() != null ? request.getPercentageWithdrawalFee() : BigDecimal.ZERO)
                    .build();
        } else {
            if (request.getMakerFeePercent() != null) fee.setMakerFeePercent(request.getMakerFeePercent());
            if (request.getTakerFeePercent() != null) fee.setTakerFeePercent(request.getTakerFeePercent());
            if (request.getFixedWithdrawalFee() != null) fee.setFixedWithdrawalFee(request.getFixedWithdrawalFee());
            if (request.getPercentageWithdrawalFee() != null) fee.setPercentageWithdrawalFee(request.getPercentageWithdrawalFee());
        }

        FeeScheduleEntity saved = feeRepository.save(fee);
        eventPublisher.publishFeesConfigured(saved, asset.getSymbol());
        log.info("Configured fee schedule for asset {} tier {}", asset.getSymbol(), tier);

        return mapToFeeResponse(saved);
    }

    @Override
    @Transactional
    public AssetResponse setDepositStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setDepositStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "DEPOSIT", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetResponse setWithdrawalStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setWithdrawalStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "WITHDRAWAL", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetResponse setTradingStatus(String symbol, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        asset.setTradingStatus(status);
        AssetEntity saved = assetRepository.save(asset);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "TRADING", status);
        return getAssetBySymbol(symbol);
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkDepositStatus(String symbol, String blockchain, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        network.setDepositStatus(status);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "NETWORK_DEPOSIT_" + blockchain, status);
        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional
    public AssetNetworkResponse setNetworkWithdrawalStatus(String symbol, String blockchain, AssetStatus status) {
        AssetEntity asset = findAssetOrThrow(symbol);
        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        network.setWithdrawalStatus(status);
        AssetNetworkEntity saved = networkRepository.save(network);
        eventPublisher.publishStatusChanged(asset.getSymbol(), "NETWORK_WITHDRAWAL_" + blockchain, status);
        return mapToNetworkResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getAllAssets() {
        return assetRepository.findAll().stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    return mapToAssetResponse(asset, networks, fees);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetResponse> getActiveTradingAssets() {
        return assetRepository.findByTradingStatus(AssetStatus.ENABLED).stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    return mapToAssetResponse(asset, networks, fees);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AssetResponse getAssetBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
        return mapToAssetResponse(asset, networks, fees);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssetNetworkResponse> getNetworksBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        return networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeeScheduleResponse> getFeeSchedulesBySymbol(String symbol) {
        AssetEntity asset = findAssetOrThrow(symbol);
        return feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<CoinDetailResponse> getListedCoins() {
        if (assetRepository.count() == 0) {
            seedDefaultAssetsIfEmpty();
        }

        List<AssetEntity> assets = assetRepository.findByTradingStatus(AssetStatus.ENABLED);
        if (assets.isEmpty()) {
            assets = assetRepository.findAll();
        }

        return assets.stream()
                .map(asset -> {
                    List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToNetworkResponse)
                            .collect(Collectors.toList());
                    List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                            .map(this::mapToFeeResponse)
                            .collect(Collectors.toList());
                    CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
                    return mapToCoinDetailResponse(asset, networks, fees, stats);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CoinDetailResponse getCoinDetail(String symbol) {
        if (assetRepository.count() == 0) {
            seedDefaultAssetsIfEmpty();
        }
        AssetEntity asset = findAssetOrThrow(symbol);
        List<AssetNetworkResponse> networks = networkRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToNetworkResponse)
                .collect(Collectors.toList());
        List<FeeScheduleResponse> fees = feeRepository.findByAssetId(asset.getId()).stream()
                .map(this::mapToFeeResponse)
                .collect(Collectors.toList());
        CoinMarketStats stats = marketDataService.getMarketStats(asset.getSymbol());
        return mapToCoinDetailResponse(asset, networks, fees, stats);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateDepositSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently " + asset.getDepositStatus() + " for asset " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getDepositStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Deposit is currently " + network.getDepositStatus() + " on " + blockchain + " for " + symbol);
        }

        if (amount != null && amount.compareTo(network.getMinDeposit()) < 0) {
            throw new InvalidAssetOperationException("Deposit amount " + amount + " " + symbol + " is below minimum deposit requirement of " + network.getMinDeposit());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void validateWithdrawalSupported(String symbol, String blockchain, BigDecimal amount) {
        AssetEntity asset = findAssetOrThrow(symbol);
        if (asset.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently " + asset.getWithdrawalStatus() + " for asset " + symbol);
        }

        AssetNetworkEntity network = findNetworkOrThrow(asset.getId(), blockchain);
        if (network.getWithdrawalStatus() != AssetStatus.ENABLED) {
            throw new InvalidAssetOperationException("Withdrawal is currently " + network.getWithdrawalStatus() + " on " + blockchain + " for " + symbol);
        }

        if (amount != null) {
            if (amount.compareTo(network.getMinWithdrawal()) < 0) {
                throw new InvalidAssetOperationException("Withdrawal amount " + amount + " " + symbol + " is below minimum requirement of " + network.getMinWithdrawal());
            }
            if (asset.getMaxWithdrawal24h() != null && amount.compareTo(asset.getMaxWithdrawal24h()) > 0) {
                throw new InvalidAssetOperationException("Withdrawal amount " + amount + " " + symbol + " exceeds 24-hour limit of " + asset.getMaxWithdrawal24h());
            }
        }
    }

    @Override
    @Transactional
    public void seedDefaultAssetsIfEmpty() {
        if (assetRepository.count() > 0) {
            return;
        }

        log.info("Seeding all 15 premier crypto assets with official CDN logos, websites, genesis dates, and networks...");

        seedCoin("OEN", "Oenexa", 9, "https://oenexa.com/logo.png",
                "https://oenexa.com", "2026-10-01", "oenexa",
                "OENEXA (OEN) is the native Layer-1 post-quantum blockchain coin of the OENEXA ecosystem. Operating with NIST Post-Quantum Cryptography (ML-DSA-65 and ML-KEM-768), PBFT consensus with sub-second finality, pure-Go WASM runtime (wazero), dual-pool privacy (transparent t-addr and shielded z-addr), and powering the Oenexa Cortex green AI data center compute grid.",
                new BigDecimal("1.0"), new BigDecimal("1.0"), new BigDecimal("500000.0"), true,
                List.of(
                        new NetworkSeed("OENEXA", "OENEXA L1 Native (ML-DSA-65)", null, 9, new BigDecimal("1.0"), new BigDecimal("1.0"), new BigDecimal("0.01"), 1, false),
                        new NetworkSeed("OENEXA_SHIELDED", "OENEXA Shielded Pool (z-addr)", null, 9, new BigDecimal("5.0"), new BigDecimal("5.0"), new BigDecimal("0.05"), 1, false)
                ));

        seedCoin("BTC", "Bitcoin", 8, "https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png",
                "https://bitcoin.org", "2009-01-03", "bitcoin",
                "Bitcoin is the world's first decentralized digital currency created by Satoshi Nakamoto in 2009. Powered by Proof-of-Work (PoW) consensus with a fixed supply cap of 21 million BTC, it serves as the premier global store of value and foundational digital reserve asset.",
                new BigDecimal("0.0001"), new BigDecimal("0.0008"), new BigDecimal("50.0"), false,
                List.of(
                        new NetworkSeed("BITCOIN", "Bitcoin Native SegWit (Bech32)", null, 8, new BigDecimal("0.0001"), new BigDecimal("0.0008"), new BigDecimal("0.0002"), 2, false),
                        new NetworkSeed("BITCOIN_LEGACY", "Bitcoin Legacy (P2SH)", null, 8, new BigDecimal("0.0001"), new BigDecimal("0.0008"), new BigDecimal("0.00025"), 2, false)
                ));

        seedCoin("ETH", "Ethereum", 18, "https://coin-images.coingecko.com/coins/images/279/large/ethereum.png",
                "https://ethereum.org", "2015-07-30", "ethereum",
                "Ethereum is a decentralized, open-source blockchain with smart contract functionality conceived by Vitalik Buterin. Running on Proof-of-Stake (PoS), Ethereum powers the majority of decentralized finance (DeFi), NFTs, and Web3 decentralized applications globally.",
                new BigDecimal("0.005"), new BigDecimal("0.010"), new BigDecimal("500.0"), false,
                List.of(
                        new NetworkSeed("ETHEREUM", "Ethereum Mainnet (ERC-20)", null, 18, new BigDecimal("0.005"), new BigDecimal("0.010"), new BigDecimal("0.0025"), 12, false),
                        new NetworkSeed("ARBITRUM", "Arbitrum One", null, 18, new BigDecimal("0.002"), new BigDecimal("0.003"), new BigDecimal("0.00025"), 20, false),
                        new NetworkSeed("OPTIMISM", "Optimism (OP Mainnet)", null, 18, new BigDecimal("0.002"), new BigDecimal("0.003"), new BigDecimal("0.00025"), 20, false),
                        new NetworkSeed("BASE", "Base", null, 18, new BigDecimal("0.002"), new BigDecimal("0.003"), new BigDecimal("0.00025"), 20, false)
                ));

        seedCoin("USDT", "Tether USD", 6, "https://coin-images.coingecko.com/coins/images/325/large/Tether.png",
                "https://tether.to", "2014-10-06", "tether",
                "Tether (USDT) is the premier fiat-collateralized stablecoin pegged 1:1 to the US Dollar, issued by Tether Limited. It provides high liquidity, frictionless multi-chain cross-border transfers, and a reliable dollar cash hedge across crypto markets.",
                new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1000000.0"), true,
                List.of(
                        new NetworkSeed("TRON", "TRON (TRC-20)", "TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1.0"), 12, false),
                        new NetworkSeed("ETHEREUM", "Ethereum (ERC-20)", "0xdAC17F958D2ee523a2206206994597C13D831ec7", 6, new BigDecimal("20.0"), new BigDecimal("30.0"), new BigDecimal("12.0"), 12, false),
                        new NetworkSeed("BSC", "BNB Smart Chain (BEP-20)", "0x55d398326f99059fF775485246999027B3197955", 18, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("0.8"), 15, false),
                        new NetworkSeed("SOLANA", "Solana (SPL)", "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwN", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1.0"), 32, false),
                        new NetworkSeed("POLYGON", "Polygon", "0xc2132D05D31c914a87C6611C10748AEb04B58e8F", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1.0"), 128, false)
                ));

        seedCoin("USDC", "USD Coin", 6, "https://coin-images.coingecko.com/coins/images/6319/large/usdc.png",
                "https://www.circle.com/en/usdc", "2018-09-26", "usd-coin",
                "USD Coin (USDC) is a fully-reserved, regulatory-compliant digital dollar stablecoin developed by Circle. Backed 100% by cash and short-dated US Treasuries with monthly attestations, USDC delivers institutional-grade dollar settlement.",
                new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1000000.0"), true,
                List.of(
                        new NetworkSeed("ETHEREUM", "Ethereum (ERC-20)", "0xA0b86991c6218b36c1d19D4a2e9Eb0cE3606eB48", 6, new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("8.0"), 12, false),
                        new NetworkSeed("SOLANA", "Solana (SPL)", "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("1.0"), 32, false),
                        new NetworkSeed("POLYGON", "Polygon", "0x3c499c542cEF5E3811e1192ce70d8cC03d5c3359", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("0.8"), 128, false),
                        new NetworkSeed("ARBITRUM", "Arbitrum One", "0xaf88d065e77c8cC2239327C5EDb3A432268e5831", 6, new BigDecimal("10.0"), new BigDecimal("10.0"), new BigDecimal("0.5"), 20, false)
                ));

        seedCoin("BNB", "BNB", 18, "https://coin-images.coingecko.com/coins/images/825/large/bnb-icon2_2x.png",
                "https://www.bnbchain.org", "2017-07-14", "binancecoin",
                "BNB is the native ecosystem token of the BNB Chain ecosystem (BSC and opBNB). Originally launched as an ERC-20 token, BNB powers transaction gas fees, governance, token sales, and high-throughput EVM decentralized finance protocols.",
                new BigDecimal("0.01"), new BigDecimal("0.02"), new BigDecimal("1000.0"), false,
                List.of(new NetworkSeed("BSC", "BNB Smart Chain (BEP-20)", null, 18, new BigDecimal("0.01"), new BigDecimal("0.02"), new BigDecimal("0.001"), 15, false)));

        seedCoin("SOL", "Solana", 9, "https://coin-images.coingecko.com/coins/images/4128/large/solana.png",
                "https://solana.com", "2020-03-20", "solana",
                "Solana is an ultra-high performance Layer 1 blockchain engineered for widespread institutional adoption. Combining Proof-of-History (PoH) with Proof-of-Stake (PoS), Solana achieves 65,000+ transactions per second with sub-second finality and negligible transaction costs.",
                new BigDecimal("0.05"), new BigDecimal("0.05"), new BigDecimal("5000.0"), false,
                List.of(new NetworkSeed("SOLANA", "Solana Native", null, 9, new BigDecimal("0.05"), new BigDecimal("0.05"), new BigDecimal("0.008"), 32, false)));

        seedCoin("TRX", "TRON", 6, "https://coin-images.coingecko.com/coins/images/1094/large/tron-logo.png",
                "https://trondao.org", "2017-09-13", "tron",
                "TRON is a decentralized blockchain operating system founded by Justin Sun. Featuring Delegated Proof-of-Stake (DPoS), TRON is renowned as the primary global network for peer-to-peer USDT stablecoin settlement with high throughput and low fees.",
                new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("5000000.0"), false,
                List.of(new NetworkSeed("TRON", "TRON Native", null, 6, new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("1.0"), 12, false)));

        seedCoin("XRP", "XRP", 6, "https://coin-images.coingecko.com/coins/images/44/large/xrp-symbol-white-128.png",
                "https://xrpl.org", "2012-06-02", "ripple",
                "XRP is the native digital asset on the decentralized, open-source XRP Ledger (XRPL). Engineered for global cross-border payments, XRPL processes transactions in 3-5 seconds using the Federated Byzantine Agreement consensus protocol with zero energy waste.",
                new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("1000000.0"), false,
                List.of(new NetworkSeed("RIPPLE", "XRP Ledger", null, 6, new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("0.15"), 1, true)));

        seedCoin("MATIC", "Polygon", 18, "https://coin-images.coingecko.com/coins/images/4713/large/polygon.png",
                "https://polygon.technology", "2017-10-01", "matic-network",
                "Polygon is a leading Ethereum scaling ecosystem providing multi-chain architectures including Polygon PoS and zero-knowledge rollups (Polygon zkEVM). MATIC facilitates transaction staking, security validation, and low-cost Layer 2 gas fees.",
                new BigDecimal("1.0"), new BigDecimal("2.0"), new BigDecimal("500000.0"), false,
                List.of(new NetworkSeed("POLYGON", "Polygon PoS Native", null, 18, new BigDecimal("1.0"), new BigDecimal("2.0"), new BigDecimal("0.1"), 128, false)));

        seedCoin("DOGE", "Dogecoin", 8, "https://coin-images.coingecko.com/coins/images/5/large/dogecoin.png",
                "https://dogecoin.com", "2013-12-06", "dogecoin",
                "Dogecoin is an open-source, peer-to-peer cryptocurrency created by Billy Markus and Jackson Palmer. Based on the Scrypt Proof-of-Work algorithm, Dogecoin has evolved from an iconic internet culture asset into an internationally recognized transactional medium.",
                new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("2000000.0"), false,
                List.of(new NetworkSeed("DOGECOIN", "Dogecoin Native", null, 8, new BigDecimal("10.0"), new BigDecimal("20.0"), new BigDecimal("2.0"), 6, false)));

        seedCoin("ADA", "Cardano", 6, "https://coin-images.coingecko.com/coins/images/975/large/cardano.png",
                "https://cardano.org", "2017-09-29", "cardano",
                "Cardano is an academic, peer-reviewed Proof-of-Stake blockchain platform founded by Charles Hoskinson. Utilizing the Ouroboros consensus protocol and the Haskell-based Plutus smart contract platform, Cardano emphasizes formal verification and sustainability.",
                new BigDecimal("5.0"), new BigDecimal("10.0"), new BigDecimal("1000000.0"), false,
                List.of(new NetworkSeed("CARDANO", "Cardano Shelley Native", null, 6, new BigDecimal("5.0"), new BigDecimal("10.0"), new BigDecimal("0.5"), 15, false)));

        seedCoin("AVAX", "Avalanche", 18, "https://coin-images.coingecko.com/coins/images/12559/large/Avalanche_Circle_RedWhite_Trans.png",
                "https://www.avax.network", "2020-09-21", "avalanche-2",
                "Avalanche is a smart contracts platform built on a novel consensus protocol providing sub-second finality. It features a multi-chain architecture with the C-Chain (EVM-compatible) and customizable sovereign application-specific Subnets.",
                new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("10000.0"), false,
                List.of(new NetworkSeed("AVALANCHE", "Avalanche C-Chain (EVM)", null, 18, new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("0.01"), 12, false)));

        seedCoin("DOT", "Polkadot", 10, "https://coin-images.coingecko.com/coins/images/12171/large/polkadot.png",
                "https://polkadot.com", "2020-05-26", "polkadot",
                "Polkadot is a sharded multichain protocol founded by Gavin Wood. It connects and secures a network of specialized blockchains (parachains), enabling cross-chain interoperability of any data or asset types with pooled Nominated Proof-of-Stake security.",
                new BigDecimal("1.0"), new BigDecimal("2.0"), new BigDecimal("50000.0"), false,
                List.of(new NetworkSeed("POLKADOT", "Polkadot Substrate Native", null, 10, new BigDecimal("1.0"), new BigDecimal("2.0"), new BigDecimal("0.1"), 2, false)));

        seedCoin("LINK", "Chainlink", 18, "https://coin-images.coingecko.com/coins/images/877/large/chainlink-new-logo.png",
                "https://chain.link", "2017-09-19", "chainlink",
                "Chainlink is the industry-standard decentralized computing platform connecting the world's financial systems to the blockchain. Chainlink provides reliable tamper-proof oracle data feeds, Cross-Chain Interoperability Protocol (CCIP), and automated smart contracts.",
                new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("20000.0"), false,
                List.of(
                        new NetworkSeed("ETHEREUM", "Ethereum (ERC-20)", "0x514910771AF9Ca656af840dff83E8264EcF986CA", 18, new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("0.25"), 12, false),
                        new NetworkSeed("ARBITRUM", "Arbitrum One", "0xf97f4df75117a78c1A5a0DBb814Af92458539FB4", 18, new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("0.05"), 20, false)
                ));

        seedCoin("ATOM", "Cosmos Hub", 6, "https://coin-images.coingecko.com/coins/images/1481/large/cosmos_hub.png",
                "https://cosmos.network", "2019-03-14", "cosmos",
                "Cosmos Hub is the economic center of the Interchain network, powered by Tendermint BFT consensus and the Inter-Blockchain Communication (IBC) protocol. ATOM is utilized for securing the Hub via staking, governance, and interchain security routing.",
                new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("20000.0"), false,
                List.of(new NetworkSeed("COSMOS", "Cosmos Hub Native", null, 6, new BigDecimal("0.5"), new BigDecimal("1.0"), new BigDecimal("0.01"), 1, true)));

        log.info("Successfully seeded all 15 premier assets into asset repository.");
    }

    private void seedCoin(String symbol, String name, int decimals, String iconUrl, String websiteUrl,
                          String launchDate, String coingeckoId, String description,
                          BigDecimal minDeposit, BigDecimal minWithdrawal, BigDecimal maxWithdrawal24h, boolean isBaseQuote,
                          List<NetworkSeed> networks) {
        AssetEntity asset = AssetEntity.builder()
                .symbol(symbol)
                .name(name)
                .decimals(decimals)
                .iconUrl(iconUrl)
                .websiteUrl(websiteUrl)
                .launchDate(launchDate)
                .coingeckoId(coingeckoId)
                .description(description)
                .depositStatus(AssetStatus.ENABLED)
                .withdrawalStatus(AssetStatus.ENABLED)
                .tradingStatus(AssetStatus.ENABLED)
                .minDeposit(minDeposit)
                .minWithdrawal(minWithdrawal)
                .maxWithdrawal24h(maxWithdrawal24h)
                .isBaseQuote(isBaseQuote)
                .build();
        AssetEntity saved = assetRepository.save(asset);

        for (NetworkSeed ns : networks) {
            AssetNetworkEntity net = AssetNetworkEntity.builder()
                    .assetId(saved.getId())
                    .blockchain(ns.blockchain)
                    .networkName(ns.networkName)
                    .contractAddress(ns.contractAddress)
                    .decimals(ns.decimals)
                    .depositStatus(AssetStatus.ENABLED)
                    .withdrawalStatus(AssetStatus.ENABLED)
                    .minDeposit(ns.minDeposit)
                    .minWithdrawal(ns.minWithdrawal)
                    .withdrawalFee(ns.withdrawalFee)
                    .confirmationCount(ns.confirmationCount)
                    .memoRequired(ns.memoRequired)
                    .gasLimit(21000L)
                    .build();
            networkRepository.save(net);
        }

        FeeScheduleEntity standardFee = FeeScheduleEntity.builder()
                .assetId(saved.getId())
                .tier("STANDARD")
                .makerFeePercent(BigDecimal.ZERO)
                .takerFeePercent(new BigDecimal("0.0500"))
                .fixedWithdrawalFee(minWithdrawal.multiply(new BigDecimal("0.1")))
                .percentageWithdrawalFee(BigDecimal.ZERO)
                .build();
        feeRepository.save(standardFee);

        FeeScheduleEntity instFee = FeeScheduleEntity.builder()
                .assetId(saved.getId())
                .tier("INSTITUTIONAL")
                .makerFeePercent(BigDecimal.ZERO)
                .takerFeePercent(new BigDecimal("0.0200"))
                .fixedWithdrawalFee(BigDecimal.ZERO)
                .percentageWithdrawalFee(BigDecimal.ZERO)
                .build();
        feeRepository.save(instFee);
    }

    private record NetworkSeed(String blockchain, String networkName, String contractAddress, int decimals,
                               BigDecimal minDeposit, BigDecimal minWithdrawal, BigDecimal withdrawalFee,
                               int confirmationCount, boolean memoRequired) {}

    private AssetEntity findAssetOrThrow(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            throw new IllegalArgumentException("Asset symbol cannot be null or empty");
        }
        return assetRepository.findBySymbolIgnoreCase(symbol.trim())
                .orElseThrow(() -> new AssetNotFoundException("Asset not found with symbol: " + symbol));
    }

    private AssetNetworkEntity findNetworkOrThrow(Long assetId, String blockchain) {
        if (blockchain == null || blockchain.trim().isEmpty()) {
            throw new IllegalArgumentException("Blockchain cannot be null or empty");
        }
        return networkRepository.findByAssetIdAndBlockchainIgnoreCase(assetId, blockchain.trim())
                .orElseThrow(() -> new NetworkNotFoundException("Network " + blockchain + " not configured for asset id: " + assetId));
    }

    private AssetResponse mapToAssetResponse(AssetEntity asset, List<AssetNetworkResponse> networks, List<FeeScheduleResponse> feeSchedules) {
        return AssetResponse.builder()
                .id(asset.getId())
                .symbol(asset.getSymbol())
                .name(asset.getName())
                .decimals(asset.getDecimals())
                .iconUrl(asset.getIconUrl())
                .websiteUrl(asset.getWebsiteUrl())
                .launchDate(asset.getLaunchDate())
                .description(asset.getDescription())
                .coingeckoId(asset.getCoingeckoId())
                .depositStatus(asset.getDepositStatus())
                .withdrawalStatus(asset.getWithdrawalStatus())
                .tradingStatus(asset.getTradingStatus())
                .minDeposit(asset.getMinDeposit())
                .minWithdrawal(asset.getMinWithdrawal())
                .maxWithdrawal24h(asset.getMaxWithdrawal24h())
                .isBaseQuote(asset.getIsBaseQuote())
                .networks(networks)
                .feeSchedules(feeSchedules)
                .createdAt(asset.getCreatedAt())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }

    private CoinDetailResponse mapToCoinDetailResponse(AssetEntity asset, List<AssetNetworkResponse> networks,
                                                      List<FeeScheduleResponse> feeSchedules, CoinMarketStats stats) {
        return CoinDetailResponse.builder()
                .id(asset.getId())
                .symbol(asset.getSymbol())
                .name(asset.getName())
                .decimals(asset.getDecimals())
                .iconUrl(asset.getIconUrl())
                .websiteUrl(asset.getWebsiteUrl())
                .launchDate(asset.getLaunchDate())
                .description(asset.getDescription())
                .coingeckoId(asset.getCoingeckoId())
                .currentPriceUsd(stats.getPrice())
                .change24hPercent(stats.getChange24h())
                .high24h(stats.getHigh24h())
                .low24h(stats.getLow24h())
                .volume24hUsd(stats.getVolume24h())
                .marketCapUsd(stats.getMarketCap())
                .circulatingSupply(stats.getCirculatingSupply())
                .totalSupply(stats.getTotalSupply())
                .maxSupply(stats.getMaxSupply())
                .depositStatus(asset.getDepositStatus())
                .withdrawalStatus(asset.getWithdrawalStatus())
                .tradingStatus(asset.getTradingStatus())
                .minDeposit(asset.getMinDeposit())
                .minWithdrawal(asset.getMinWithdrawal())
                .maxWithdrawal24h(asset.getMaxWithdrawal24h())
                .isBaseQuote(asset.getIsBaseQuote())
                .networks(networks)
                .feeSchedules(feeSchedules)
                .createdAt(asset.getCreatedAt())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }

    private AssetNetworkResponse mapToNetworkResponse(AssetNetworkEntity network) {
        return AssetNetworkResponse.builder()
                .id(network.getId())
                .assetId(network.getAssetId())
                .blockchain(network.getBlockchain())
                .networkName(network.getNetworkName())
                .contractAddress(network.getContractAddress())
                .decimals(network.getDecimals())
                .depositStatus(network.getDepositStatus())
                .withdrawalStatus(network.getWithdrawalStatus())
                .minDeposit(network.getMinDeposit())
                .minWithdrawal(network.getMinWithdrawal())
                .withdrawalFee(network.getWithdrawalFee())
                .confirmationCount(network.getConfirmationCount())
                .memoRequired(network.getMemoRequired())
                .gasLimit(network.getGasLimit())
                .createdAt(network.getCreatedAt())
                .updatedAt(network.getUpdatedAt())
                .build();
    }

    private FeeScheduleResponse mapToFeeResponse(FeeScheduleEntity fee) {
        return FeeScheduleResponse.builder()
                .id(fee.getId())
                .assetId(fee.getAssetId())
                .networkId(fee.getNetworkId())
                .tier(fee.getTier())
                .makerFeePercent(fee.getMakerFeePercent())
                .takerFeePercent(fee.getTakerFeePercent())
                .fixedWithdrawalFee(fee.getFixedWithdrawalFee())
                .percentageWithdrawalFee(fee.getPercentageWithdrawalFee())
                .updatedAt(fee.getUpdatedAt())
                .build();
    }
}
