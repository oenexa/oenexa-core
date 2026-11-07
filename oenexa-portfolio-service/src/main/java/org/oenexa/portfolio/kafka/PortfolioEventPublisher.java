package org.oenexa.portfolio.kafka;

import org.oenexa.portfolio.dto.PortfolioSummaryDto;
import org.oenexa.portfolio.dto.PositionDto;

public interface PortfolioEventPublisher {
    void publishPortfolioUpdated(PortfolioSummaryDto summary);
    void publishPositionChanged(String userId, PositionDto position);
}
