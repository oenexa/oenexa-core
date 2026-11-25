package org.oenexa.asset.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Institutional global catalog of default supported digital assets, contracts, and listings.
 */
public final class AssetMasterCatalog {

    private AssetMasterCatalog() {
    }

    public record DiscoveredCoinDefinition(
            String symbol, String name, String slug, String category, int decimals,
            String websiteUrl, String whitepaperUrl, String explorerUrl, String iconUrl,
            String coingeckoId, String cmcId, String launchDate, String description,
            BigDecimal totalSupply, BigDecimal circulatingSupply, BigDecimal maxSupply,
            List<ContractSpec> contracts,
            List<ListingSpec> listings,
            List<String> tags
    ) {}

    public record ContractSpec(String networkId, String address, String standard, int decimals) {}

    public record ListingSpec(String exchange, String pair, BigDecimal liquidity, BigDecimal volume) {}

    public static List<DiscoveredCoinDefinition> masterDefinitions() {
        return MASTER_CATALOG;
    }

    private static final List<DiscoveredCoinDefinition> MASTER_CATALOG = List.of(
        new DiscoveredCoinDefinition(
            "ONXC", "Oenexa", "oenexa", "Layer 1", 18,
            "https://oenexa.com", "https://oenexa.com/whitepaper.pdf", "https://explorer.oenexa.com",
            "https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png", "oenexa", "oenexa",
            "2026-10-01", "Oenexa Sovereign Layer-1 post-quantum PQC-secured digital currency.",
            new BigDecimal("100000000"), new BigDecimal("10000000"), new BigDecimal("100000000"),
            List.of(
                new ContractSpec("OENEXA", "native", "PQC_L1", 18),
                new ContractSpec("ETHEREUM", "0x0000000000000000000000000000000000000001", "ERC20", 18)
            ),
            List.of(new ListingSpec("OENEXA", "ONXCUSDT", new BigDecimal("95.5"), new BigDecimal("92.0"))),
            List.of("Layer 1", "PQC", "Quantum-Safe", "Native")
        ),
        new DiscoveredCoinDefinition(
            "BTC", "Bitcoin", "bitcoin", "Layer 1", 8,
            "https://bitcoin.org", "https://bitcoin.org/bitcoin.pdf", "https://mempool.space",
            "https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png", "bitcoin", "1",
            "2009-01-03", "Decentralized peer-to-peer electronic cash system and global digital gold.",
            new BigDecimal("21000000"), new BigDecimal("19780000"), new BigDecimal("21000000"),
            List.of(
                new ContractSpec("BITCOIN", "native", "UTXO", 8),
                new ContractSpec("BSC", "0x7130d2A12B9BCbFAe4f2634d864A1Ee1Ce3Ead9c", "BEP20", 18)
            ),
            List.of(
                new ListingSpec("BINANCE", "BTCUSDT", new BigDecimal("99.9"), new BigDecimal("99.8")),
                new ListingSpec("COINBASE", "BTCUSD", new BigDecimal("99.5"), new BigDecimal("99.1")),
                new ListingSpec("KRAKEN", "BTCUSD", new BigDecimal("98.9"), new BigDecimal("97.5")),
                new ListingSpec("OKX", "BTCUSDT", new BigDecimal("99.2"), new BigDecimal("98.8")),
                new ListingSpec("BYBIT", "BTCUSDT", new BigDecimal("99.0"), new BigDecimal("98.7"))
            ),
            List.of("Layer 1", "PoW", "Store of Value")
        ),
        new DiscoveredCoinDefinition(
            "ETH", "Ethereum", "ethereum", "Layer 1", 18,
            "https://ethereum.org", "https://ethereum.org/en/whitepaper/", "https://etherscan.io",
            "https://coin-images.coingecko.com/coins/images/279/large/ethereum.png", "ethereum", "1027",
            "2015-07-30", "Decentralized, open-source blockchain with smart contract functionality.",
            new BigDecimal("120400000"), new BigDecimal("120400000"), null,
            List.of(
                new ContractSpec("ETHEREUM", "native", "EVM", 18),
                new ContractSpec("ARBITRUM", "native", "EVM_L2", 18),
                new ContractSpec("OPTIMISM", "native", "EVM_L2", 18),
                new ContractSpec("BASE", "native", "EVM_L2", 18)
            ),
            List.of(
                new ListingSpec("BINANCE", "ETHUSDT", new BigDecimal("99.8"), new BigDecimal("99.7")),
                new ListingSpec("COINBASE", "ETHUSD", new BigDecimal("99.6"), new BigDecimal("99.3")),
                new ListingSpec("KRAKEN", "ETHUSD", new BigDecimal("98.7"), new BigDecimal("97.2")),
                new ListingSpec("OKX", "ETHUSDT", new BigDecimal("99.1"), new BigDecimal("98.5")),
                new ListingSpec("BYBIT", "ETHUSDT", new BigDecimal("98.9"), new BigDecimal("98.4"))
            ),
            List.of("Layer 1", "Smart Contracts", "PoS", "DeFi")
        ),
        new DiscoveredCoinDefinition(
            "USDT", "Tether USD", "tether", "Stablecoin", 6,
            "https://tether.to", "https://tether.to/en/whitepaper", "https://etherscan.io/token/0xdac17f958d2ee523a2206206994597c13d831ec7",
            "https://coin-images.coingecko.com/coins/images/325/large/Tether.png", "tether", "825",
            "2014-10-06", "Premier fiat-collateralized stablecoin pegged 1:1 to the US Dollar.",
            new BigDecimal("118000000000"), new BigDecimal("118000000000"), null,
            List.of(
                new ContractSpec("ETHEREUM", "0xdac17f958d2ee523a2206206994597c13d831ec7", "ERC20", 6),
                new ContractSpec("TRON", "TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t", "TRC20", 6),
                new ContractSpec("BSC", "0x55d398326f99059ff775485246999027b3197955", "BEP20", 18),
                new ContractSpec("SOLANA", "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB", "SPL", 6),
                new ContractSpec("POLYGON", "0xc2132D05D31c914a87C6611C10748AEb04B58e8F", "ERC20", 6)
            ),
            List.of(
                new ListingSpec("BINANCE", "USDTDAI", new BigDecimal("99.9"), new BigDecimal("99.5")),
                new ListingSpec("OKX", "USDTUSDC", new BigDecimal("99.4"), new BigDecimal("99.0")),
                new ListingSpec("BYBIT", "USDCUSDT", new BigDecimal("99.1"), new BigDecimal("98.9"))
            ),
            List.of("Stablecoin", "USD Pegged", "DeFi")
        ),
        new DiscoveredCoinDefinition(
            "USDC", "USD Coin", "usd-coin", "Stablecoin", 6,
            "https://circle.com/usdc", "https://circle.com/whitepaper", "https://etherscan.io/token/0xa0b86991c6218b36c1d19d4a2e9eb0ce3606eb48",
            "https://coin-images.coingecko.com/coins/images/6319/large/usdc.png", "usd-coin", "3408",
            "2018-09-26", "Fully reserved regulated digital dollar stablecoin developed by Circle.",
            new BigDecimal("35000000000"), new BigDecimal("35000000000"), null,
            List.of(
                new ContractSpec("ETHEREUM", "0xa0b86991c6218b36c1d19d4a2e9eb0ce3606eb48", "ERC20", 6),
                new ContractSpec("SOLANA", "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v", "SPL", 6),
                new ContractSpec("BASE", "0x833589fCD6eDb6E08f4c7C32D4f71b54bdA02913", "ERC20", 6),
                new ContractSpec("POLYGON", "0x3c499c542cEF5E3811e1192ce70d8cC03d5c3359", "ERC20", 6),
                new ContractSpec("ARBITRUM", "0xaf88d065e77c8cC2239327C5EDb3A432268e5831", "ERC20", 6)
            ),
            List.of(
                new ListingSpec("COINBASE", "USDCUSD", new BigDecimal("99.9"), new BigDecimal("99.8")),
                new ListingSpec("BINANCE", "USDCUSDT", new BigDecimal("99.8"), new BigDecimal("99.6"))
            ),
            List.of("Stablecoin", "USD Pegged", "Regulated")
        ),
        new DiscoveredCoinDefinition(
            "SOL", "Solana", "solana", "Layer 1", 9,
            "https://solana.com", "https://solana.com/solana-whitepaper.pdf", "https://solscan.io",
            "https://coin-images.coingecko.com/coins/images/4128/large/solana.png", "solana", "5426",
            "2020-03-20", "Solana is an ultra-high performance Layer 1 blockchain combining Proof of History and PoS.",
            new BigDecimal("580000000"), new BigDecimal("470000000"), null,
            List.of(new ContractSpec("SOLANA", "native", "SVM", 9)),
            List.of(
                new ListingSpec("BINANCE", "SOLUSDT", new BigDecimal("99.4"), new BigDecimal("99.2")),
                new ListingSpec("COINBASE", "SOLUSD", new BigDecimal("99.1"), new BigDecimal("98.8")),
                new ListingSpec("BYBIT", "SOLUSDT", new BigDecimal("98.8"), new BigDecimal("98.5"))
            ),
            List.of("Layer 1", "PoH", "High Throughput", "DeFi")
        ),
        new DiscoveredCoinDefinition(
            "BNB", "BNB Chain", "bnb", "Layer 1", 18,
            "https://bnbchain.org", "https://www.bnbchain.org/whitepaper", "https://bscscan.com",
            "https://coin-images.coingecko.com/coins/images/825/large/bnb-icon2_2x.png", "binancecoin", "1839",
            "2017-07-14", "Native ecosystem fuel token of the BNB Chain and BSC ecosystem.",
            new BigDecimal("145000000"), new BigDecimal("145000000"), new BigDecimal("200000000"),
            List.of(
                new ContractSpec("BSC", "native", "EVM", 18),
                new ContractSpec("ETHEREUM", "0xB8c77482e45F1F44dE1745F52C74426C631bDD52", "ERC20", 18)
            ),
            List.of(new ListingSpec("BINANCE", "BNBUSDT", new BigDecimal("99.9"), new BigDecimal("99.9"))),
            List.of("Layer 1", "EVM", "Exchange Token")
        ),
        new DiscoveredCoinDefinition(
            "TRX", "TRON", "tron", "Layer 1", 6,
            "https://trondao.org", "https://tron.network/whitepaper", "https://tronscan.org",
            "https://coin-images.coingecko.com/coins/images/1094/large/tron-logo.png", "tron", "1958",
            "2017-09-13", "Decentralized blockchain operating system specializing in high-throughput USDT settlement.",
            new BigDecimal("86500000000"), new BigDecimal("86500000000"), null,
            List.of(new ContractSpec("TRON", "native", "TVM", 6)),
            List.of(new ListingSpec("BINANCE", "TRXUSDT", new BigDecimal("98.5"), new BigDecimal("98.1"))),
            List.of("Layer 1", "DPoS", "Payments")
        ),
        new DiscoveredCoinDefinition(
            "XRP", "XRP", "xrp", "Layer 1", 6,
            "https://xrpl.org", "https://xrpl.org/resources.html", "https://xrpscan.com",
            "https://coin-images.coingecko.com/coins/images/44/large/xrp-symbol-white-128.png", "ripple", "52",
            "2012-06-02", "High-speed, low-cost decentralized asset on the XRP Ledger for international payments.",
            new BigDecimal("99987000000"), new BigDecimal("56000000000"), new BigDecimal("100000000000"),
            List.of(new ContractSpec("RIPPLE", "native", "XRPL", 6)),
            List.of(
                new ListingSpec("BINANCE", "XRPUSDT", new BigDecimal("98.8"), new BigDecimal("98.4")),
                new ListingSpec("KRAKEN", "XRPUSD", new BigDecimal("97.5"), new BigDecimal("96.8"))
            ),
            List.of("Layer 1", "Payments", "Cross-Border")
        ),
        new DiscoveredCoinDefinition(
            "MATIC", "Polygon", "polygon", "Layer 2", 18,
            "https://polygon.technology", "https://polygon.technology/papers", "https://polygonscan.com",
            "https://coin-images.coingecko.com/coins/images/4713/large/polygon.png", "matic-network", "3890",
            "2017-10-01", "Leading Ethereum scaling architecture delivering high-speed PoS and zkEVM rollups.",
            new BigDecimal("10000000000"), new BigDecimal("10000000000"), new BigDecimal("10000000000"),
            List.of(
                new ContractSpec("POLYGON", "native", "EVM", 18),
                new ContractSpec("ETHEREUM", "0x7D1AfA7B718fb893dB30A3aBc0Cfc608AaCfeBB0", "ERC20", 18)
            ),
            List.of(new ListingSpec("BINANCE", "MATICUSDT", new BigDecimal("98.4"), new BigDecimal("98.0"))),
            List.of("Layer 2", "EVM", "zkRollup", "Scaling")
        ),
        new DiscoveredCoinDefinition(
            "AVAX", "Avalanche", "avalanche-2", "Layer 1", 18,
            "https://avax.network", "https://avax.network/whitepaper", "https://snowtrace.io",
            "https://coin-images.coingecko.com/coins/images/12559/large/Avalanche_Circle_RedWhite_Trans.png", "avalanche-2", "5805",
            "2020-09-21", "Scalable smart contract platform powered by Avalanche consensus and subnets.",
            new BigDecimal("720000000"), new BigDecimal("405000000"), new BigDecimal("720000000"),
            List.of(new ContractSpec("AVALANCHE", "native", "EVM", 18)),
            List.of(new ListingSpec("BINANCE", "AVAXUSDT", new BigDecimal("98.1"), new BigDecimal("97.9"))),
            List.of("Layer 1", "Subnets", "DeFi")
        ),
        new DiscoveredCoinDefinition(
            "LINK", "Chainlink", "chainlink", "DeFi", 18,
            "https://chain.link", "https://chain.link/whitepaper", "https://etherscan.io/token/0x514910771af9ca656af840dff83e8264ecf986ca",
            "https://coin-images.coingecko.com/coins/images/877/large/chainlink-new-logo.png", "chainlink", "1975",
            "2017-09-19", "Industry-standard decentralized computing platform and decentralized oracle network.",
            new BigDecimal("1000000000"), new BigDecimal("608000000"), new BigDecimal("1000000000"),
            List.of(
                new ContractSpec("ETHEREUM", "0x514910771af9ca656af840dff83e8264ecf986ca", "ERC20", 18),
                new ContractSpec("BSC", "0xF8A0BF9cF54Bb92F17374d9e9A321E6a111a51bD", "BEP20", 18),
                new ContractSpec("POLYGON", "0xb0897686c545045aFc77CF20eC7A532E3120E0F1", "ERC20", 18)
            ),
            List.of(new ListingSpec("BINANCE", "LINKUSDT", new BigDecimal("98.2"), new BigDecimal("97.8"))),
            List.of("DeFi", "Oracle", "Infrastructure")
        ),
        new DiscoveredCoinDefinition(
            "DOGE", "Dogecoin", "dogecoin", "Layer 1", 8,
            "https://dogecoin.com", "https://dogecoin.com", "https://dogechain.info",
            "https://coin-images.coingecko.com/coins/images/5/large/dogecoin.png", "dogecoin", "74",
            "2013-12-06", "Open-source peer-to-peer cryptocurrency favored worldwide.",
            new BigDecimal("144000000000"), new BigDecimal("144000000000"), null,
            List.of(new ContractSpec("DOGECOIN", "native", "UTXO", 8)),
            List.of(new ListingSpec("BINANCE", "DOGEUSDT", new BigDecimal("98.5"), new BigDecimal("98.0"))),
            List.of("Layer 1", "Meme", "Payments", "PoW")
        ),
        new DiscoveredCoinDefinition(
            "ADA", "Cardano", "cardano", "Layer 1", 6,
            "https://cardano.org", "https://cardano.org/research", "https://cardanoscan.io",
            "https://coin-images.coingecko.com/coins/images/975/large/cardano.png", "cardano", "2010",
            "2017-09-29", "Proof-of-stake blockchain platform built on peer-reviewed research and evidence-based development.",
            new BigDecimal("45000000000"), new BigDecimal("35600000000"), new BigDecimal("45000000000"),
            List.of(new ContractSpec("CARDANO", "native", "UTXO", 6)),
            List.of(new ListingSpec("BINANCE", "ADAUSDT", new BigDecimal("98.3"), new BigDecimal("98.0"))),
            List.of("Layer 1", "PoS", "Smart Contracts")
        ),
        new DiscoveredCoinDefinition(
            "DOT", "Polkadot", "polkadot", "Layer 0", 10,
            "https://polkadot.network", "https://polkadot.network/whitepaper", "https://polkadot.subscan.io",
            "https://coin-images.coingecko.com/coins/images/12171/large/polkadot.png", "polkadot", "6636",
            "2020-05-26", "Next-generation multi-chain protocol enabling diverse blockchains to transfer messages and value.",
            new BigDecimal("1430000000"), new BigDecimal("1430000000"), null,
            List.of(new ContractSpec("POLKADOT", "native", "Substrate", 10)),
            List.of(new ListingSpec("BINANCE", "DOTUSDT", new BigDecimal("98.1"), new BigDecimal("97.7"))),
            List.of("Layer 0", "Interoperability", "Substrate")
        ),
        new DiscoveredCoinDefinition(
            "ATOM", "Cosmos Hub", "cosmos", "Layer 0", 6,
            "https://cosmos.network", "https://cosmos.network/whitepaper", "https://mintscan.io/cosmos",
            "https://coin-images.coingecko.com/coins/images/1481/large/cosmos_hub.png", "cosmos", "3794",
            "2019-03-14", "Ever-expanding ecosystem of interconnected decentralized applications and blockchain services.",
            new BigDecimal("390000000"), new BigDecimal("390000000"), null,
            List.of(new ContractSpec("COSMOS", "native", "CosmosSDK", 6)),
            List.of(new ListingSpec("BINANCE", "ATOMUSDT", new BigDecimal("97.9"), new BigDecimal("97.5"))),
            List.of("Layer 0", "IBC", "Interoperability")
        )
    );
}
