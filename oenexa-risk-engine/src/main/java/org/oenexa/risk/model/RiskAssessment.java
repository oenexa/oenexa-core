package org.oenexa.risk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskAssessment {

    private String assessmentId;
    private BigDecimal score;
    private RiskLevel level;
    private RiskRecommendation recommendation;
    private List<String> factors;
    private LocalDateTime timestamp;
}
