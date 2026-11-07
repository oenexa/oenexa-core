package org.oenexa.monitoring.dto;

import lombok.*;
import org.oenexa.monitoring.entity.ChainType;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MonitoredChainResponse {
    private Long id;
    private String blockchain;
    private ChainType chainType;
    private String networkName;
    private String rpcUrl;
    private Long lastScannedBlock;
    private Integer confirmationThreshold;
    private Boolean isActive;
    private Long scanIntervalMs;
    private Instant updatedAt;
}
