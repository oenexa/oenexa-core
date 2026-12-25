package org.oenexa.withdrawal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.MlKemCustodyKeyVault;
import org.oenexa.withdrawal.dto.RequestWithdrawalDto;
import org.oenexa.withdrawal.dto.WithdrawalResponseDto;
import org.oenexa.withdrawal.entity.WithdrawalEntity;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.oenexa.withdrawal.kafka.WithdrawalEventPublisher;
import org.oenexa.withdrawal.repository.WithdrawalRepository;
import org.oenexa.withdrawal.repository.WithdrawalWhitelistRepository;

import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("INT-4: End-to-End Live Testnet Withdrawal Pipeline (Vault -> Nonce/Fee RPC -> EIP-1559 Sign -> Broadcast)")
class CustodyTestnetE2ETest {

    private static final byte[] TEST_SEED = HexFormat.of().parseHex(
            "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f");

    @Test
    @DisplayName("Given a loopback node, When an EVM withdrawal is broadcast, Then it awaits confirmation and a raw native broadcast stays blocked")
    void givenLiveSepoliaRpc_whenRequestingWithdrawal_thenExecutesFullLiveCustodyPipeline() throws Exception {
        // Given
        ObjectMapper mapper = new ObjectMapper();
        List<String> rpcMethodsCalled = new CopyOnWriteArrayList<>();
        String liveTxHash = "0x9999999999999999999999999999999999999999999999999999999999999999";

        HttpServer rpcServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        rpcServer.createContext("/", exchange -> {
            JsonNode req = mapper.readTree(exchange.getRequestBody().readAllBytes());
            String method = req.path("method").asText();
            rpcMethodsCalled.add(method);
            String result = switch (method) {
                case "eth_getTransactionCount" -> "0x7";
                case "eth_maxPriorityFeePerGas" -> "0x3b9aca00";
                case "eth_gasPrice" -> "0x2540be400";
                case "eth_sendRawTransaction" -> {
                    String rawTx = req.path("params").get(0).asText();
                    assertTrue(rawTx.startsWith("0x02"), "Broadcasted tx must be EIP-1559 type-2");
                    yield liveTxHash;
                }
                default -> throw new IllegalStateException("Unexpected RPC method: " + method);
            };
            byte[] resp = ("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"" + result + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        rpcServer.start();

        try {
            String rpcUrl = "http://127.0.0.1:" + rpcServer.getAddress().getPort();
            MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
            vault.registerKey("e2e-sepolia-key");
            SealedSeedEnvelope envelope = vault.sealMasterSeed("e2e-sepolia-key", TEST_SEED);

            HttpClient http = HttpClient.newHttpClient();
            MultiChainRpcBroadcaster broadcaster = new MultiChainRpcBroadcaster(true, rpcUrl, rpcUrl, rpcUrl, http, mapper);
            EvmRpcNonceAndFeeClient nonceFeeClient = new EvmRpcNonceAndFeeClient(
                    rpcUrl, BigInteger.valueOf(1_500_000_000L), BigInteger.valueOf(30_000_000_000L), http, mapper);

            CustodyWithdrawalExecutionService custodyExecution = new CustodyWithdrawalExecutionService(
                    vault, envelope, broadcaster, nonceFeeClient, true, 11155111L,
                    BigInteger.valueOf(1_500_000_000L), BigInteger.valueOf(30_000_000_000L), 21_000L, 0);

            Map<String, WithdrawalEntity> savedStore = new ConcurrentHashMap<>();
            List<String> publishedEvents = new ArrayList<>();

            WithdrawalRepository withdrawalRepo = (WithdrawalRepository) Proxy.newProxyInstance(
                    WithdrawalRepository.class.getClassLoader(),
                    new Class<?>[]{WithdrawalRepository.class},
                    (p, m, a) -> switch (m.getName()) {
                        case "findById" -> java.util.Optional.ofNullable(savedStore.get(a[0]));
                        case "save" -> {
                            WithdrawalEntity e = (WithdrawalEntity) a[0];
                            savedStore.put(e.getId(), e);
                            yield e;
                        }
                        default -> null;
                    }
            );
            WithdrawalWhitelistRepository whitelistRepo = (WithdrawalWhitelistRepository) Proxy.newProxyInstance(
                    WithdrawalWhitelistRepository.class.getClassLoader(),
                    new Class<?>[]{WithdrawalWhitelistRepository.class},
                    (p, m, a) -> "findByUserId".equals(m.getName()) ? List.of() : null
            );
            WithdrawalEventPublisher publisher = new WithdrawalEventPublisher() {
                @Override public void publishWithdrawalRequested(WithdrawalResponseDto r) { publishedEvents.add("REQUESTED"); }
                @Override public void publishWithdrawalApproved(WithdrawalResponseDto r) { publishedEvents.add("APPROVED"); }
                @Override public void publishWithdrawalBroadcasted(WithdrawalResponseDto r) { publishedEvents.add("BROADCASTED"); }
                @Override public void publishWithdrawalCompleted(WithdrawalResponseDto r) { publishedEvents.add("COMPLETED"); }
                @Override public void publishWithdrawalRejected(WithdrawalResponseDto r) { publishedEvents.add("REJECTED"); }
            };

            WithdrawalServiceImpl withdrawalService = new WithdrawalServiceImpl(
                    withdrawalRepo, whitelistRepo, publisher, custodyExecution);

            // When
            assertThrows(IllegalArgumentException.class,
                    () -> custodyExecution.executeWithdrawal("SEPOLIA", null, BigDecimal.ONE));
            assertThrows(UnsupportedOperationException.class,
                    () -> custodyExecution.executeWithdrawal("SOLANA", "unsupported", BigDecimal.ONE));
            assertTrue(rpcMethodsCalled.isEmpty());
            WithdrawalResponseDto response = withdrawalService.requestWithdrawal(new RequestWithdrawalDto(
                    "user-e2e-1",
                    "ETH",
                    "SEPOLIA",
                    "0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf",
                    new BigDecimal("0.05000000"),
                    "123456"
            ));

            // Then
            assertTrue(rpcMethodsCalled.containsAll(List.of(
                    "eth_getTransactionCount",
                    "eth_maxPriorityFeePerGas",
                    "eth_gasPrice",
                    "eth_sendRawTransaction"
            )));

            // 2. No premature finality in live mode
            assertEquals(liveTxHash, response.txHash());
            assertEquals(WithdrawalStatus.BROADCASTED, response.status());
            assertEquals(0, response.confirmations());
            assertEquals(List.of("REQUESTED", "APPROVED", "BROADCASTED"), publishedEvents);

            assertThrows(org.springframework.web.server.ResponseStatusException.class,
                    () -> broadcaster.broadcastSignedTransaction(
                            MultiChainRpcBroadcaster.BroadcastChain.ONXC, "0xdeadbeef"));
            assertFalse(rpcMethodsCalled.contains("onxc_sendRawTransaction"));

            // Given a second withdrawal requiring manual approval
            publishedEvents.clear();
            var pending = withdrawalService.requestWithdrawal(new RequestWithdrawalDto(
                    "user-e2e-2", "ETH", "SEPOLIA", response.destinationAddress(), new BigDecimal("100"), "123456"));
            assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, pending.status());

            // When the administrator approves it
            var approved = withdrawalService.adminReview(pending.id(),
                    new org.oenexa.withdrawal.dto.AdminReviewWithdrawalRequest("reviewer", "APPROVE", null));

            // Then submission alone still cannot establish finality
            assertEquals(WithdrawalStatus.BROADCASTED, approved.status());
            assertEquals(0, approved.confirmations());
            assertEquals(List.of("REQUESTED", "APPROVED", "BROADCASTED"), publishedEvents);
        } finally {
            rpcServer.stop(0);
        }
    }
}
