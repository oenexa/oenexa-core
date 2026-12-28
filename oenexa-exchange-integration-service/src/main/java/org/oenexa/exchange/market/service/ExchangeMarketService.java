package org.oenexa.exchange.market.service;

import jakarta.annotation.PostConstruct;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.connector.ExchangeConnector;
import org.oenexa.exchange.connector.ExchangeConnectorRegistry;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeStatusDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.dto.ExchangeTradeDto;
import org.oenexa.exchange.market.entity.ExchangeAccountEntity;
import org.oenexa.exchange.market.entity.ExchangeAccountStatus;
import org.oenexa.exchange.market.repository.ExchangeAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Exchange venue status registry and real-time market data service (tickers, order books, prices, trades).
 */
@Service
public class ExchangeMarketService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeMarketService.class);

    private final ExchangeConnectorRegistry connectorRegistry;
    private final ExchangeAccountRepository accountRepository;

    public ExchangeMarketService(
            ExchangeConnectorRegistry connectorRegistry,
            ExchangeAccountRepository accountRepository
    ) {
        this.connectorRegistry = connectorRegistry;
        this.accountRepository = accountRepository;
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

    public List<ExchangeStatusDto> getAllExchangeStatuses() {
        return accountRepository.findAll().stream()
                .map(this::mapToStatusDto)
                .collect(Collectors.toList());
    }

    public ExchangeStatusDto getExchangeStatus(ExchangeId exchangeId) {
        ExchangeAccountEntity acc = accountRepository.findByExchangeId(exchangeId)
                .orElseThrow(() -> new IllegalArgumentException("Exchange not registered: " + exchangeId));
        return mapToStatusDto(acc);
    }

    public ExchangeTickerDto getTicker(ExchangeId exchangeId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getTicker(symbol);
    }

    public ExchangeOrderBookDto getOrderBook(ExchangeId exchangeId, String symbol, int depth) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getOrderBook(symbol, depth);
    }

    public BigDecimal getPrice(ExchangeId exchangeId, String symbol) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getPrice(symbol);
    }

    public List<ExchangeTradeDto> getTradeHistory(ExchangeId exchangeId, String symbol, int limit) {
        ExchangeConnector connector = connectorRegistry.getConnector(exchangeId);
        return connector.getTradeHistory(symbol, limit);
    }

    private ExchangeAccountEntity createAccount(
            String id,
            ExchangeId exchangeId,
            String name,
            String tier,
            BigDecimal makerFee,
            BigDecimal takerFee,
            int latency
    ) {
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
}
