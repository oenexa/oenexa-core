package org.oenexa.exchange.market;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.market.dto.ExchangeStatusDto;
import org.oenexa.exchange.market.entity.ExchangeAccountStatus;
import org.oenexa.exchange.market.repository.ExchangeAccountRepository;
import org.oenexa.exchange.market.service.ExchangeMarketService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("ExchangeMarketService: Venue Status Registry & Market Data Feeds")
class ExchangeMarketServiceTest {

    @Autowired
    private ExchangeMarketService marketService;

    @Autowired
    private ExchangeAccountRepository accountRepository;

    @Test
    @DisplayName("Given ExchangeMarketService, When initialized, Then 8 tier-1 exchange accounts including Bitget are available")
    void givenMarketService_whenInitialized_thenEightExchangesIncludingBitgetAreAvailable() {
        // Given / When
        List<ExchangeStatusDto> statuses = marketService.getAllExchangeStatuses();

        // Then
        assertEquals(8, statuses.size());

        ExchangeStatusDto binance = marketService.getExchangeStatus(ExchangeId.BINANCE);
        assertNotNull(binance);
        assertEquals(ExchangeAccountStatus.ONLINE, binance.status());
        assertTrue(binance.websocketConnected());
        assertTrue(binance.supportedSymbols().contains("BTC-USDT"));

        ExchangeStatusDto bitget = marketService.getExchangeStatus(ExchangeId.BITGET);
        assertEquals(ExchangeId.BITGET, bitget.exchangeId());
    }

    @Test
    @DisplayName("Given market data queries and missing account edge case, When queried via ExchangeMarketService, Then returns feeds or throws")
    void givenMarketQueriesAndMissingAccount_whenQueried_thenReturnsFeedsOrThrows() {
        // Given / When / Then
        assertNotNull(marketService.getTicker(ExchangeId.BITGET, "BTC-USDT"));
        assertNotNull(marketService.getOrderBook(ExchangeId.BITGET, "BTC-USDT", 5));
        assertTrue(marketService.getPrice(ExchangeId.BITGET, "BTC-USDT").signum() > 0);
        assertEquals(5, marketService.getTradeHistory(ExchangeId.BITGET, "BTC-USDT", 5).size());

        accountRepository.deleteAll();
        assertThrows(IllegalArgumentException.class, () -> marketService.getExchangeStatus(ExchangeId.BINANCE));
    }
}
