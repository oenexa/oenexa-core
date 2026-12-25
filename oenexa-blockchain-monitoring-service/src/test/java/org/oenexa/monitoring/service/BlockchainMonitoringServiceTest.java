package org.oenexa.monitoring.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.entity.MonitoredChainEntity;
import org.oenexa.monitoring.exception.DepositNotFoundException;
import org.oenexa.monitoring.exception.GlobalMonitoringExceptionHandler;
import org.oenexa.monitoring.exception.UnsupportedChainException;
import org.oenexa.monitoring.repository.BlockchainDepositRepository;
import org.oenexa.monitoring.repository.MonitoredAddressRepository;
import org.oenexa.monitoring.repository.MonitoredChainRepository;
import org.oenexa.monitoring.scanner.BlockchainNodeScanner;
import org.oenexa.monitoring.scanner.BlockchainScannerRegistry;
import org.oenexa.monitoring.scanner.SimulatedRpcClientProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("BlockchainMonitoringService, ScannerRegistry & ExceptionHandler BDD Suite")
class BlockchainMonitoringServiceTest {

    @Autowired
    private BlockchainMonitoringServiceImpl monitoringService;

    @Autowired
    private DepositProcessingService depositService;

    @Autowired
    private BlockchainScannerRegistry scannerRegistry;

    @Autowired
    private MonitoredChainRepository chainRepository;

    @Autowired
    private MonitoredAddressRepository addressRepository;

    @Autowired
    private BlockchainDepositRepository depositRepository;

    @Autowired
    private SimulatedRpcClientProvider simulatedRpc;

    @Test
    @DisplayName("Given registered scanners, When querying the registry, Then return matching scanners and handle null or unknown chains")
    void resolvesScannersFromRegistry() {
        // Given / When
        var ethScanner = scannerRegistry.getScanner("ETHEREUM");
        var missingNull = scannerRegistry.getScanner(null);
        var missingUnknown = scannerRegistry.getScanner("UNKNOWN_CHAIN");

        // Then
        assertTrue(ethScanner.isPresent());
        assertTrue(missingNull.isEmpty());
        assertTrue(missingUnknown.isEmpty());
        assertTrue(scannerRegistry.getAllScanners().size() >= 5);
    }

    @Test
    @DisplayName("Given failover RPC endpoints, When registering and resolving endpoints, Then sanitize backups and validate inputs")
    void managesFailoverRpcUrls() {
        // Given
        MonitoredChainEntity eth = chainRepository.findByBlockchainIgnoreCase("ETHEREUM").orElseThrow();

        // When
        monitoringService.registerFailoverRpcUrls(" ethereum ", Arrays.asList(" https://backup-1.local ", " ", null, "https://backup-2.local"));
        List<String> resolved = monitoringService.resolveRpcEndpoints(eth);
        List<String> resolvedNull = monitoringService.resolveRpcEndpoints(null);
        List<String> resolvedBlank = monitoringService.resolveRpcEndpoints(MonitoredChainEntity.builder().blockchain(null).rpcUrl(" ").build());

        // Then
        assertEquals(3, resolved.size());
        assertEquals("https://backup-1.local", resolved.get(1));
        assertEquals("https://backup-2.local", resolved.get(2));
        assertTrue(resolvedNull.isEmpty());
        assertTrue(resolvedBlank.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> monitoringService.registerFailoverRpcUrls(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> monitoringService.registerFailoverRpcUrls(" ", List.of()));
        assertThrows(IllegalArgumentException.class, () -> monitoringService.registerFailoverRpcUrls("ETHEREUM", null));
    }

    @Test
    @DisplayName("Given monitored chains and pending deposits, When scanning blocks and checking confirmations, Then update checkpoints and handle errors gracefully")
    void scansBlocksAdvancesCheckpointsAndChecksPendingConfirmations() {
        // Given
        depositRepository.deleteAll();
        addressRepository.deleteAll();
        monitoringService.initDefaultChainsIfEmpty(); // already populated branch

        String ethDest = "0x" + "3".repeat(40);
        depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                .userId(501L).walletId(51L).blockchain("ETHEREUM").currency("ETH").address(ethDest).build());

        // When: direct scanBlock on ETHEREUM
        List<DetectedTransactionDto> txs = monitoringService.scanBlock("ETHEREUM", 20000000L);

        // Then
        assertEquals(2, txs.size());
        assertEquals(20000000L, monitoringService.getChain("ETHEREUM").getLastScannedBlock());
        assertThrows(UnsupportedChainException.class, () -> monitoringService.getChain("UNKNOWN_CHAIN"));
        assertThrows(UnsupportedChainException.class, () -> monitoringService.updateLastScannedBlock("UNKNOWN_CHAIN", 1L));
        assertThrows(UnsupportedChainException.class, () -> monitoringService.scanBlock("UNKNOWN_CHAIN", 1L));
        assertThrows(UnsupportedChainException.class, () -> monitoringService.scanBlock("RIPPLE", 1L));

        // Given: active chains with lastScannedBlock == 0 and lastScannedBlock > 0 (where nextBlock triggers scanner failure on mismatch)
        MonitoredChainEntity btc = chainRepository.findByBlockchainIgnoreCase("BITCOIN").orElseThrow();
        btc.setLastScannedBlock(0L);
        chainRepository.save(btc);

        MonitoredChainEntity sol = chainRepository.findByBlockchainIgnoreCase("SOLANA").orElseThrow();
        sol.setLastScannedBlock(270000049L);
        chainRepository.save(sol);

        MonitoredChainEntity eth = chainRepository.findByBlockchainIgnoreCase("ETHEREUM").orElseThrow();
        eth.setLastScannedBlock(10L); // nextBlock=11 mismatches simulated block 20000000 -> caught inside scanLatestBlocksForAllChains
        chainRepository.save(eth);

        // When
        monitoringService.scanLatestBlocksForAllChains();

        // Then
        assertEquals(840005L, monitoringService.getChain("BITCOIN").getLastScannedBlock());
        assertEquals(270000050L, monitoringService.getChain("SOLANA").getLastScannedBlock());

        // Given: pending deposits (one valid ETH, one chain without scanner, one unknown chain)
        depositRepository.save(BlockchainDepositEntity.builder()
                .depositId("DEP-PEND-ETH").txHash("0xpending-eth").blockchain("ETHEREUM").currency("ETH")
                .amount(BigDecimal.ONE).destinationAddress(ethDest).userId(501L).walletId(51L)
                .blockNumber(19999980L).confirmationCount(1).requiredConfirmations(12).status(DepositStatus.PENDING).build());
        depositRepository.save(BlockchainDepositEntity.builder()
                .depositId("DEP-PEND-XRP").txHash("0xpending-xrp").blockchain("RIPPLE").currency("XRP")
                .amount(BigDecimal.ONE).destinationAddress("rAddr").userId(501L).walletId(51L)
                .blockNumber(1L).confirmationCount(1).requiredConfirmations(2).status(DepositStatus.PENDING).build());
        depositRepository.save(BlockchainDepositEntity.builder()
                .depositId("DEP-PEND-UNKNOWN").txHash("0xpending-unk").blockchain("NONEXISTENT").currency("UNK")
                .amount(BigDecimal.ONE).destinationAddress("unk").userId(501L).walletId(51L)
                .blockNumber(1L).confirmationCount(1).requiredConfirmations(2).status(DepositStatus.PENDING).build());

        // When
        monitoringService.checkPendingDepositsConfirmations();

        // Then
        assertEquals(DepositStatus.CONFIRMED, depositService.getDepositByTxHash("0xpending-eth").getStatus());
    }

    @Test
    @DisplayName("Given failing scanner during confirmation checks, When checking pending confirmations, Then swallow per-deposit exception and keep loop alive")
    void handlesScannerFailureDuringConfirmationCheck() {
        // Given
        BlockchainNodeScanner failingScanner = new BlockchainNodeScanner() {
            @Override public org.oenexa.monitoring.entity.ChainType getChainType() { return org.oenexa.monitoring.entity.ChainType.EVM; }
            @Override public boolean supports(String blockchain) { return "ETHEREUM".equalsIgnoreCase(blockchain); }
            @Override public Long getLatestBlockNumber(String rpcUrl) { throw new IllegalStateException("RPC down"); }
            @Override public List<DetectedTransactionDto> scanBlock(String b, String u, Long n) { return List.of(); }
        };
        var isolatedService = new BlockchainMonitoringServiceImpl(
                chainRepository, depositRepository, new BlockchainScannerRegistry(List.of(failingScanner)), depositService);
        depositRepository.save(BlockchainDepositEntity.builder()
                .depositId("DEP-ERR-ETH").txHash("0xerr-eth").blockchain("ETHEREUM").currency("ETH")
                .amount(BigDecimal.ONE).destinationAddress("0x" + "5".repeat(40)).userId(502L).walletId(52L)
                .blockNumber(1L).confirmationCount(1).requiredConfirmations(12).status(DepositStatus.PENDING).build());

        // When / Then (does not throw)
        assertDoesNotThrow(isolatedService::checkPendingDepositsConfirmations);
    }

    @Test
    @DisplayName("Given monitoring exceptions, When handled by GlobalMonitoringExceptionHandler, Then return accurate HTTP status codes and structured errors")
    void mapsAllMonitoringExceptionsToHttpResponses() throws Exception {
        // Given
        GlobalMonitoringExceptionHandler handler = new GlobalMonitoringExceptionHandler();
        var bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "blockchain", "must not be blank"));
        MethodParameter param = new MethodParameter(String.class.getMethod("valueOf", Object.class), 0);
        MethodArgumentNotValidException validationEx = new MethodArgumentNotValidException(param, bindingResult);

        // When
        var notFound = handler.handleDepositNotFound(new DepositNotFoundException("missing deposit"));
        var unsupported = handler.handleUnsupportedChain(new UnsupportedChainException("bad chain"));
        var illegalArg = handler.handleIllegalArgument(new IllegalArgumentException("bad arg"));
        var validation = handler.handleValidation(validationEx);
        var general = handler.handleGeneral(new RuntimeException("boom"));

        // Then
        assertEquals(HttpStatus.NOT_FOUND, notFound.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, unsupported.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, illegalArg.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, validation.getStatusCode());
        assertEquals("must not be blank", validation.getBody().getData().get("blockchain"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, general.getStatusCode());
    }
}
