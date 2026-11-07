package org.oenexa.liquidity.service;

import org.oenexa.liquidity.dto.LiquidityVenueDto;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

@Component
public class LiquidityVenueRegistry {

    private final Map<String, LiquidityVenueDto> venues = new LinkedHashMap<>();

    public LiquidityVenueRegistry() {
        venues.put("BINANCE", new LiquidityVenueDto(
            "BINANCE", "Binance Spot", "ONLINE",
            new BigDecimal("0.000750"), new BigDecimal("0.000750"),
            24, new BigDecimal("4250000000.00"), new BigDecimal("0.99")
        ));
        venues.put("COINBASE", new LiquidityVenueDto(
            "COINBASE", "Coinbase Advanced Trade", "ONLINE",
            new BigDecimal("0.004000"), new BigDecimal("0.006000"),
            48, new BigDecimal("2100000000.00"), new BigDecimal("0.98")
        ));
        venues.put("KRAKEN", new LiquidityVenueDto(
            "KRAKEN", "Kraken Pro", "ONLINE",
            new BigDecimal("0.001600"), new BigDecimal("0.002600"),
            35, new BigDecimal("1150000000.00"), new BigDecimal("0.97")
        ));
        venues.put("OKX", new LiquidityVenueDto(
            "OKX", "OKX Global", "ONLINE",
            new BigDecimal("0.000800"), new BigDecimal("0.001000"),
            31, new BigDecimal("2800000000.00"), new BigDecimal("0.98")
        ));
        venues.put("BYBIT", new LiquidityVenueDto(
            "BYBIT", "Bybit Spot", "ONLINE",
            new BigDecimal("0.001000"), new BigDecimal("0.001000"),
            28, new BigDecimal("2500000000.00"), new BigDecimal("0.98")
        ));
        venues.put("KUCOIN", new LiquidityVenueDto(
            "KUCOIN", "KuCoin Spot", "ONLINE",
            new BigDecimal("0.001000"), new BigDecimal("0.001000"),
            42, new BigDecimal("1300000000.00"), new BigDecimal("0.96")
        ));
        venues.put("BITSTAMP", new LiquidityVenueDto(
            "BITSTAMP", "Bitstamp Institutional", "ONLINE",
            new BigDecimal("0.003000"), new BigDecimal("0.004000"),
            52, new BigDecimal("650000000.00"), new BigDecimal("0.97")
        ));
    }

    public List<LiquidityVenueDto> getAllVenues() {
        return new ArrayList<>(venues.values());
    }

    public Optional<LiquidityVenueDto> getVenue(String exchangeId) {
        return Optional.ofNullable(venues.get(exchangeId.toUpperCase()));
    }
}
