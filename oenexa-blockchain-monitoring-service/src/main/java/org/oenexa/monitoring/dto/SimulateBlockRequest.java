package org.oenexa.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimulateBlockRequest {
    @NotBlank(message = "blockchain is required")
    private String blockchain;

    @NotNull(message = "blockNumber is required")
    private Long blockNumber;

    private String blockHash;

    private List<DetectedTransactionDto> transactions;
}
