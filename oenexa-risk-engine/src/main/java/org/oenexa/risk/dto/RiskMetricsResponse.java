package org.oenexa.risk.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskMetricsResponse {

    private String engineStatus;
    private long totalEventsProcessed;
    private long highRiskAlertsTriggered;
    private String lastAssessmentId;
}
