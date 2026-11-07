package org.oenexa.wallet.dto;

import lombok.Builder;

@Builder
public record RebalanceCustodyRequest(
        String currency
) {}
