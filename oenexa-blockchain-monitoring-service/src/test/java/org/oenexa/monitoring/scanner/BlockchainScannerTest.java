package org.oenexa.monitoring.scanner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Blockchain Node Scanners Test Suite")
class BlockchainScannerTest {

    @Autowired
    private OenexaNodeScanner oenexaScanner;
    @Autowired
    private BitcoinNodeScanner bitcoinScanner;

    @Autowired
    private EvmNodeScanner evmScanner;

    @Autowired
    private TronNodeScanner tronScanner;

    @Autowired
    private SolanaNodeScanner solanaScanner;

    @Test
    @DisplayName("Bitcoin Scanner - Get latest block and decode transaction")
    void testBitcoinScanner() {
        assertTrue(bitcoinScanner.supports("BITCOIN"));
        Long height = bitcoinScanner.getLatestBlockNumber("https://simulated-btc-node");
        assertNotNull(height);
        assertEquals(840005L, height);

        List<DetectedTransactionDto> txs = bitcoinScanner.scanBlock("BITCOIN", "https://simulated-btc-node", 840005L);
        assertFalse(txs.isEmpty());
        DetectedTransactionDto tx = txs.get(0);
        assertEquals("btc-tx-123456", tx.getTxHash());
        assertEquals("BTC", tx.getCurrency());
        assertEquals(0, tx.getAmount().compareTo(new BigDecimal("1.5")));
        assertEquals("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", tx.getDestinationAddress());
    }

    @Test
    @DisplayName("EVM Scanner - Get latest block, decode native ETH and ERC-20 USDT token transfers")
    void testEvmScanner() {
        assertTrue(evmScanner.supports("ETHEREUM"));
        assertTrue(evmScanner.supports("BSC"));
        assertTrue(evmScanner.supports("POLYGON"));

        Long blockNum = evmScanner.getLatestBlockNumber("https://simulated-eth-node");
        assertNotNull(blockNum);
        assertEquals(20000000L, blockNum);

        List<DetectedTransactionDto> txs = evmScanner.scanBlock("ETHEREUM", "https://simulated-eth-node", 20000000L);
        assertEquals(2, txs.size());

        // Native ETH transfer
        DetectedTransactionDto nativeTx = txs.stream().filter(t -> "ETH".equals(t.getCurrency())).findFirst().orElse(null);
        assertNotNull(nativeTx);
        assertEquals("0xevmtx123", nativeTx.getTxHash());
        assertEquals(new BigDecimal("1.000000000000000000"), nativeTx.getAmount());

        // ERC-20 USDT transfer (100 USDT = 100,000,000 units with 6 decimals)
        DetectedTransactionDto erc20Tx = txs.stream().filter(t -> "USDT".equals(t.getCurrency())).findFirst().orElse(null);
        assertNotNull(erc20Tx);
        assertEquals("0xerc20tx456", erc20Tx.getTxHash());
        assertEquals(new BigDecimal("100.000000"), erc20Tx.getAmount());
    }

    @Test
    @DisplayName("TRON Scanner - Get latest block and decode TRX transfer")
    void testTronScanner() {
        assertTrue(tronScanner.supports("TRON"));
        Long blockNum = tronScanner.getLatestBlockNumber("https://simulated-tron-node");
        assertNotNull(blockNum);
        assertEquals(62000010L, blockNum);

        List<DetectedTransactionDto> txs = tronScanner.scanBlock("TRON", "https://simulated-tron-node", 62000010L);
        assertFalse(txs.isEmpty());
        DetectedTransactionDto tx = txs.get(0);
        assertEquals("tron-tx-999888", tx.getTxHash());
        assertEquals("TRX", tx.getCurrency());
        assertEquals(new BigDecimal("100.000000"), tx.getAmount());
        assertEquals("TTestUserTronAddress111111111111111", tx.getDestinationAddress());
    }

    @Test
    @DisplayName("Solana Scanner - Get slot and decode native SOL transfer")
    void testSolanaScanner() {
        assertTrue(solanaScanner.supports("SOLANA"));
        Long slot = solanaScanner.getLatestBlockNumber("https://simulated-solana-node");
        assertNotNull(slot);
        assertEquals(270000050L, slot);

        List<DetectedTransactionDto> txs = solanaScanner.scanBlock("SOLANA", "https://simulated-solana-node", 270000050L);
        assertFalse(txs.isEmpty());
        DetectedTransactionDto tx = txs.get(0);
        assertEquals("sol-signature-111111111", tx.getTxHash());
        assertEquals("SOL", tx.getCurrency());
        assertEquals(new BigDecimal("5.000000000"), tx.getAmount());
        assertEquals("SolTestUserDestinationAddress11111111111", tx.getDestinationAddress());
    }

    @Test
    @DisplayName("OENEXA L1 Scanner - Get latest block and decode native ONXC transfer with 9 decimals")
    void testOenexaScanner() {
        assertTrue(oenexaScanner.supports("OENEXA"));
        assertTrue(oenexaScanner.supports("ONXC"));
        assertTrue(oenexaScanner.supports("OENEXA_PQC"));

        Long blockNum = oenexaScanner.getLatestBlockNumber("http://127.0.0.1:8545");
        assertNotNull(blockNum);
        assertEquals(10500L, blockNum);

        List<DetectedTransactionDto> txs = oenexaScanner.scanBlock("OENEXA", "http://127.0.0.1:8545", 10500L);
        assertFalse(txs.isEmpty());
        DetectedTransactionDto tx = txs.get(0);
        assertEquals("0xoenexatxhash111122223333444455556666777788889999aaaabbbbccccddddeeee", tx.getTxHash());
        assertEquals("OENEXA", tx.getBlockchain());
        assertEquals("ONXC", tx.getCurrency());
        assertEquals(new BigDecimal("25.000000000"), tx.getAmount());
        assertEquals("0xbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", tx.getDestinationAddress());
    }
}