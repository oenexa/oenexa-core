package org.oenexa.exchange.service;

import jakarta.annotation.PostConstruct;
import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.*;
import org.oenexa.exchange.kafka.ExchangeEventPublisher;
import org.oenexa.exchange.repository.ExchangeAccountRepository;
import org.oenexa.exchange.repository.ExchangeCredentialsRepository;
import org.oenexa.exchange.repository.ExchangeOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ExchangeIntegrationServiceImpl implements ExchangeIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeIntegrationServiceImpl.class);

    private final ExchangeConnectorRegistry connectorRegistry;
    private final ExchangeCredentialsRepository credentialsRepository;
    private final ExchangeAccountRepository accountRepository;
    private final ExchangeOrderRepository orderRepository;
    private final ExchangeEventPublisher eventPublisher;

    @org.springframework.beans.factory.annotation.Value("${oenexa.exchange.encryption-key:${EXCHANGE_ENCRYPTION_KEY:}}")
    private String encryptionKey;

    public ExchangeIntegrationServiceImpl(
            ExchangeConnectorRegistry connectorRegistry,
            ExchangeCredentialsRepository credentialsRepository,
            ExchangeAccountRepository accountRepository,
            ExchangeOrderRepository orderRepository,
            ExchangeEventPublisher eventPublisher) {
        this.connectorRegistry = connectorRegistry;
        this.credentialsRepository = credentialsRepository;
        this.accountRepository = accountRepository;
        this.orderRepository = orderRepository;
        this.eventPublisher = eventPublisher;
    }

    @PostConstruct
    @Transactional
    public void initDefaultAccounts() {
        if (accountRepository.count() == 0) {
            log.info("Initializing pre-seeded default Tier-1 exchange accounts in registry");
            List<ExchangeAccountEntity> defaults = List.of(
                createAccount("exch-001-binance", ExchangeId.BINANCE, "Binance Spot", "VIP_1", new BigDecimal("0.000750"), new BigDecimal("0.000750"), 24),
                createAccount("exch-002-coinbase", ExchangeId.COINBASE, "Coinbase Advanced Trade", "TIER_1", new BigDecimal("0.004000"), new BigDecimal("0.006000"), 48),
                createAccount("exch-003-kraken", ExchangeId.KRAKEN, "Kraken Pro", "PRO_1", new BigDecimal("0.001600"), new BigDecimal("0.002600"), 35),
                createAccount("exch-004-okx", ExchangeId.OKX, "OKX Global", "VIP_1", new BigDecimal("0.000800"), new BigDecimal("0.001000"), 31),
                createAccount("exch-005-bybit", ExchangeId.BYBIT, "Bybit Spot", "VIP_1", new BigDecimal("0.001000"), new BigDecimal("0.001000"), 28),
                createAccount("exch-006-kucoin", ExchangeId.KUCOIN, "KuCoin Spot", "LV_1", new BigDecimal("0.001000"), new BigDecimal("0.001000"), 42),
                createAccount("exch-007-bitstamp", ExchangeId.BITSTAMP, "Bitstamp Institutional", "TIER_1", new BigDecimal("0.003000"), new BigDecimal("0.004000"), 52),
                createAccount("exch-008-bitget", ExchangeId.BITGET, "Bitget Spot v2", "VIP_1", new BigDecimal("0.001000"), new BigDecimal("0.001000"), 28)
            );
            accountRepository.saveAll(defaults);
        }
    }

    private ExchangeAccountEntity createAccount(String id, ExchangeId exchangeId, String name, String tier, BigDecimal makerFee, BigDecimal takerFee, int latency) {
        ExchangeAccountEntity acc = new ExchangeAccountEntity();
        acc.setId(id);
        acc.setExchangeId(exchangeId);
        acc.setExchangeName(name);
        acc.setAccountTier(tier);
        acc.setMakerFeeRate(makerFee);
        acc.setTakerFeeRate(takerFee);
        acc.setLastLatencyMs(latency);
        acc.setStatus(ExchangeAccountStatus.ONLINE);
        acc.setWebsocketConnected(true);
        acc.setSupportedSymbols("BTC-USDT,ETH-USDT,SOL-USDT,BNB-USDT,XRP-USDT,DOGE-USDT,ADA-USDT,AVAX-USDT,DOT-USDT,LINK-USDT,ATOM-USDT,TRX-USDT,MATIC-USDT,USDC-USDT");
        acc.setUpdatedAt(Instant.now());
        return acc;
    }

    @Override
    public List<ExchangeStatusDto> getAllExchangeStatuses() {
        return accountRepository.findAll().stream()
            .map(this::mapToStatusDto)
            .collect(Collectors.toList());
    }

    @Override
    public ExchangeStatusDto getExchangeStatus(ExchangeId exchangeId) {
        ExchangeAccountEntity acc = accountRepository.findByExchangeId(exchangeId)
            .orElseThrow(() -> new IllegalArgumentException("Exchange not registered: " + exchangeId));
        return mapToStatusDto(acc);
    }

    @Override
    public ExchangeTickerDto getTicker(ExchangeId exchangeId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getTicker(symbol);
    }

    @Override
    public ExchangeOrderBookDto getOrderBook(ExchangeId exchangeId, String symbol, int depth) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getOrderBook(symbol, depth);
    }

    @Override
    public BigDecimal getPrice(ExchangeId exchangeId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getPrice(symbol);
    }

    @Override
    @Transactional
    public ExchangeOrderResponseDto placeOrder(ExchangeId exchangeId, ExchangeOrderRequestDto request) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);

        ExchangeCredentialsEntity credentials = credentialsRepository
            .findByExchangeIdAndStatus(exchangeId, ExchangeCredentialsStatus.ACTIVE)
            .orElse(null);

        // Record Order in PENDING status
        ExchangeOrderEntity entity = new ExchangeOrderEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setExchangeId(exchangeId);
        entity.setClientOrderId(request.clientOrderId());
        entity.setSymbol(request.symbol());
        entity.setSide(request.side());
        entity.setOrderType(request.orderType());
        entity.setPrice(request.price());
        entity.setQuantity(request.quantity());
        entity.setStatus(ExchangeOrderStatus.PENDING);
        orderRepository.save(entity);

        // Execute via Connector
        ExchangeOrderResponseDto response = connector.placeOrder(request, credentials);

        // Update Order with Execution details
        entity.setExchangeOrderId(response.exchangeOrderId());
        entity.setExecutedQuantity(response.executedQuantity());
        entity.setCumulativeQuoteQty(response.cumulativeQuoteQty());
        entity.setStatus(response.status());
        entity.setRawResponse(response.message());
        orderRepository.save(entity);

        eventPublisher.publishOrderPlaced(response);
        if (response.status() == ExchangeOrderStatus.FILLED) {
            eventPublisher.publishOrderFilled(response);
        }

        return response;
    }

    @Override
    @Transactional
    public ExchangeOrderResponseDto cancelOrder(ExchangeId exchangeId, String exchangeOrderId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);

        ExchangeCredentialsEntity credentials = credentialsRepository
            .findByExchangeIdAndStatus(exchangeId, ExchangeCredentialsStatus.ACTIVE)
            .orElse(null);

        ExchangeOrderResponseDto response = connector.cancelOrder(exchangeOrderId, symbol, credentials);

        Optional<ExchangeOrderEntity> orderOpt = orderRepository.findByExchangeIdAndExchangeOrderId(exchangeId, exchangeOrderId);
        orderOpt.ifPresent(order -> {
            order.setStatus(ExchangeOrderStatus.CANCELLED);
            orderRepository.save(order);
        });

        eventPublisher.publishOrderCancelled(response);
        return response;
    }

    @Override
    public List<ExchangeBalanceDto> getBalances(ExchangeId exchangeId) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        ExchangeCredentialsEntity credentials = credentialsRepository
            .findByExchangeIdAndStatus(exchangeId, ExchangeCredentialsStatus.ACTIVE)
            .orElse(null);

        return connector.getBalances(credentials);
    }

    @Override
    public List<ExchangeTradeDto> getTradeHistory(ExchangeId exchangeId, String symbol, int limit) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getTradeHistory(symbol, limit);
    }

    @Override
    @Transactional
    public ExchangeCredentialsResponse registerCredentials(RegisterExchangeCredentialsRequest request) {
        String key = requireEncryptionKey();
        ExchangeCredentialsEntity entity = new ExchangeCredentialsEntity();
        entity.setExchangeId(request.exchangeId());
        entity.setAccountLabel(request.accountLabel());
        entity.setApiKeyEncrypted(request.apiKey() != null ? org.oenexa.common.util.AesEncryptionUtils.encrypt(request.apiKey(), key) : null);
        entity.setApiSecretEncrypted(request.apiSecret() != null ? org.oenexa.common.util.AesEncryptionUtils.encrypt(request.apiSecret(), key) : null);
        entity.setPassphraseEncrypted(request.passphrase() != null ? org.oenexa.common.util.AesEncryptionUtils.encrypt(request.passphrase(), key) : null);
        entity.setIsTestnet(request.isTestnet() != null && request.isTestnet());
        entity.setStatus(ExchangeCredentialsStatus.ACTIVE);
        entity.setTradingEnabled(true);

        ExchangeCredentialsEntity saved = credentialsRepository.save(entity);
        eventPublisher.publishExchangeConnected(saved.getExchangeId(), saved.getAccountLabel());

        return mapToCredentialsResponse(saved);
    }

    @Override
    @Transactional
    public ExchangeCredentialsResponse validateAndActivate(String credentialsId) {
        ExchangeCredentialsEntity entity = credentialsRepository.findById(credentialsId)
            .orElseThrow(() -> new IllegalArgumentException("Credentials not found: " + credentialsId));

        ExchangeConnector connector = connectorRegistry.getConnector(entity.getExchangeId());
        boolean isValid = connector.validateCredentials(entity);

        if (isValid) {
            entity.setStatus(ExchangeCredentialsStatus.ACTIVE);
            entity.setTradingEnabled(true);
        } else {
            entity.setStatus(ExchangeCredentialsStatus.INVALID_CREDENTIALS);
            entity.setTradingEnabled(false);
        }

        ExchangeCredentialsEntity saved = credentialsRepository.save(entity);
        return mapToCredentialsResponse(saved);
    }

    @Override
    public List<ExchangeCredentialsResponse> getCredentials(ExchangeId exchangeId) {
        List<ExchangeCredentialsEntity> list = exchangeId != null 
            ? credentialsRepository.findByExchangeId(exchangeId)
            : credentialsRepository.findAll();

        return list.stream()
            .map(this::mapToCredentialsResponse)
            .collect(Collectors.toList());
    }

    private ExchangeStatusDto mapToStatusDto(ExchangeAccountEntity acc) {
        return new ExchangeStatusDto(
            acc.getExchangeId(),
            acc.getExchangeName(),
            acc.getAccountTier(),
            acc.getMakerFeeRate(),
            acc.getTakerFeeRate(),
            acc.getLastLatencyMs(),
            acc.getStatus(),
            acc.getWebsocketConnected(),
            acc.getSupportedSymbols(),
            acc.getUpdatedAt()
        );
    }

    private String requireEncryptionKey() {
        if (encryptionKey == null || encryptionKey.isBlank()) {
            throw new IllegalStateException("Exchange encryption key (oenexa.exchange.encryption-key / EXCHANGE_ENCRYPTION_KEY) must be configured");
        }
        return encryptionKey;
    }

    private ExchangeCredentialsResponse mapToCredentialsResponse(ExchangeCredentialsEntity entity) {
        String key = entity.getApiKeyEncrypted();
        String plainKey = key;
        if (key != null && key.startsWith("v1:")) {
            try {
                plainKey = org.oenexa.common.util.AesEncryptionUtils.decrypt(key, requireEncryptionKey());
            } catch (Exception ex) {
                plainKey = key;
            }
        }
        String masked = (plainKey != null && plainKey.length() > 8)
            ? plainKey.substring(0, 4) + "..." + plainKey.substring(plainKey.length() - 4)
            : "****";

        return new ExchangeCredentialsResponse(
            entity.getId(),
            entity.getExchangeId(),
            entity.getAccountLabel(),
            masked,
            entity.getIsTestnet(),
            entity.getStatus(),
            entity.getTradingEnabled(),
            entity.getCreatedAt()
        );
    }
}
