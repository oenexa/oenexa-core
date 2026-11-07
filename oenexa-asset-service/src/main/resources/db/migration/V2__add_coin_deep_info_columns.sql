-- ═════════════════════════════════════════════════════════════════════
-- V2: Add Coin Deep Metadata Columns and Populate 15 Premier Assets
-- Includes: website_url, launch_date, description, coingecko_id
-- ═════════════════════════════════════════════════════════════════════

ALTER TABLE assets ADD COLUMN website_url VARCHAR(255);
ALTER TABLE assets ADD COLUMN launch_date VARCHAR(30);
ALTER TABLE assets ADD COLUMN description TEXT;
ALTER TABLE assets ADD COLUMN coingecko_id VARCHAR(50);

-- 1. BTC (Bitcoin)
UPDATE assets SET 
    website_url = 'https://bitcoin.org',
    launch_date = '2009-01-03',
    coingecko_id = 'bitcoin',
    description = 'Bitcoin is the world\'\'s first decentralized digital currency created by Satoshi Nakamoto in 2009. Powered by Proof-of-Work (PoW) consensus with a fixed supply cap of 21 million BTC, it serves as the premier global store of value and foundational digital reserve asset.'
WHERE symbol = 'BTC';

-- 2. ETH (Ethereum)
UPDATE assets SET 
    website_url = 'https://ethereum.org',
    launch_date = '2015-07-30',
    coingecko_id = 'ethereum',
    description = 'Ethereum is a decentralized, open-source blockchain with smart contract functionality conceived by Vitalik Buterin. Running on Proof-of-Stake (PoS), Ethereum powers the majority of decentralized finance (DeFi), NFTs, and Web3 decentralized applications globally.'
WHERE symbol = 'ETH';

-- 3. USDT (Tether USD)
UPDATE assets SET 
    website_url = 'https://tether.to',
    launch_date = '2014-10-06',
    coingecko_id = 'tether',
    description = 'Tether (USDT) is the premier fiat-collateralized stablecoin pegged 1:1 to the US Dollar, issued by Tether Limited. It provides high liquidity, frictionless multi-chain cross-border transfers, and a reliable dollar cash hedge across crypto markets.'
WHERE symbol = 'USDT';

-- 4. USDC (USD Coin)
UPDATE assets SET 
    website_url = 'https://www.circle.com/en/usdc',
    launch_date = '2018-09-26',
    coingecko_id = 'usd-coin',
    description = 'USD Coin (USDC) is a fully-reserved, regulatory-compliant digital dollar stablecoin developed by Circle. Backed 100% by cash and short-dated US Treasuries with monthly attestations, USDC delivers institutional-grade dollar settlement.'
WHERE symbol = 'USDC';

-- 5. BNB (BNB)
UPDATE assets SET 
    website_url = 'https://www.bnbchain.org',
    launch_date = '2017-07-14',
    coingecko_id = 'binancecoin',
    description = 'BNB is the native ecosystem token of the BNB Chain ecosystem (BSC and opBNB). Originally launched as an ERC-20 token, BNB powers transaction gas fees, governance, token sales, and high-throughput EVM decentralized finance protocols.'
WHERE symbol = 'BNB';

-- 6. SOL (Solana)
UPDATE assets SET 
    website_url = 'https://solana.com',
    launch_date = '2020-03-20',
    coingecko_id = 'solana',
    description = 'Solana is an ultra-high performance Layer 1 blockchain engineered for widespread institutional adoption. Combining Proof-of-History (PoH) with Proof-of-Stake (PoS), Solana achieves 65,000+ transactions per second with sub-second finality and negligible transaction costs.'
WHERE symbol = 'SOL';

-- 7. TRX (TRON)
UPDATE assets SET 
    website_url = 'https://trondao.org',
    launch_date = '2017-09-13',
    coingecko_id = 'tron',
    description = 'TRON is a decentralized blockchain operating system founded by Justin Sun. Featuring Delegated Proof-of-Stake (DPoS), TRON is renowned as the primary global network for peer-to-peer USDT stablecoin settlement with high throughput and low fees.'
WHERE symbol = 'TRX';

-- 8. XRP (XRP)
UPDATE assets SET 
    website_url = 'https://xrpl.org',
    launch_date = '2012-06-02',
    coingecko_id = 'ripple',
    description = 'XRP is the native digital asset on the decentralized, open-source XRP Ledger (XRPL). Engineered for global cross-border payments, XRPL processes transactions in 3-5 seconds using the Federated Byzantine Agreement consensus protocol with zero energy waste.'
WHERE symbol = 'XRP';

-- 9. MATIC (Polygon)
UPDATE assets SET 
    website_url = 'https://polygon.technology',
    launch_date = '2017-10-01',
    coingecko_id = 'matic-network',
    description = 'Polygon is a leading Ethereum scaling ecosystem providing multi-chain architectures including Polygon PoS and zero-knowledge rollups (Polygon zkEVM). MATIC facilitates transaction staking, security validation, and low-cost Layer 2 gas fees.'
WHERE symbol = 'MATIC';

-- 10. DOGE (Dogecoin)
UPDATE assets SET 
    website_url = 'https://dogecoin.com',
    launch_date = '2013-12-06',
    coingecko_id = 'dogecoin',
    description = 'Dogecoin is an open-source, peer-to-peer cryptocurrency created by Billy Markus and Jackson Palmer. Based on the Scrypt Proof-of-Work algorithm, Dogecoin has evolved from an iconic internet culture asset into an internationally recognized transactional medium.'
WHERE symbol = 'DOGE';

-- 11. ADA (Cardano)
UPDATE assets SET 
    website_url = 'https://cardano.org',
    launch_date = '2017-09-29',
    coingecko_id = 'cardano',
    description = 'Cardano is an academic, peer-reviewed Proof-of-Stake blockchain platform founded by Charles Hoskinson. Utilizing the Ouroboros consensus protocol and the Haskell-based Plutus smart contract platform, Cardano emphasizes formal verification and sustainability.'
WHERE symbol = 'ADA';

-- 12. AVAX (Avalanche)
UPDATE assets SET 
    website_url = 'https://www.avax.network',
    launch_date = '2020-09-21',
    coingecko_id = 'avalanche-2',
    description = 'Avalanche is a smart contracts platform built on a novel consensus protocol providing sub-second finality. It features a multi-chain architecture with the C-Chain (EVM-compatible) and customizable sovereign application-specific Subnets.'
WHERE symbol = 'AVAX';

-- 13. DOT (Polkadot)
UPDATE assets SET 
    website_url = 'https://polkadot.com',
    launch_date = '2020-05-26',
    coingecko_id = 'polkadot',
    description = 'Polkadot is a sharded multichain protocol founded by Gavin Wood. It connects and secures a network of specialized blockchains (parachains), enabling cross-chain interoperability of any data or asset types with pooled Nominated Proof-of-Stake security.'
WHERE symbol = 'DOT';

-- 14. LINK (Chainlink)
UPDATE assets SET 
    website_url = 'https://chain.link',
    launch_date = '2017-09-19',
    coingecko_id = 'chainlink',
    description = 'Chainlink is the industry-standard decentralized computing platform connecting the world\'\'s financial systems to the blockchain. Chainlink provides reliable tamper-proof oracle data feeds, Cross-Chain Interoperability Protocol (CCIP), and automated smart contracts.'
WHERE symbol = 'LINK';

-- 15. ATOM (Cosmos Hub)
UPDATE assets SET 
    website_url = 'https://cosmos.network',
    launch_date = '2019-03-14',
    coingecko_id = 'cosmos',
    description = 'Cosmos Hub is the economic center of the Interchain network, powered by Tendermint BFT consensus and the Inter-Blockchain Communication (IBC) protocol. ATOM is utilized for securing the Hub via staking, governance, and interchain security routing.'
WHERE symbol = 'ATOM';
