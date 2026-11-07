package org.oenexa.marketdata.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderBookSnapshot {
    private String symbol;
    private List<PriceLevel> bids;
    private List<PriceLevel> asks;
    private Instant timestamp;
}
