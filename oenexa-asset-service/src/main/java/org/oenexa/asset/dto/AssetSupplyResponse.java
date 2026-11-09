package org.oenexa.asset.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetSupplyResponse {
    private String symbol;
    private BigDecimal totalSupply;
    private BigDecimal circulatingSupply;
    private BigDecimal maxSupply;
    private BigDecimal burnedSupply;
    private BigDecimal lockedSupply;
    private BigDecimal treasurySupply;
    private Instant lastSyncedAt;
}
