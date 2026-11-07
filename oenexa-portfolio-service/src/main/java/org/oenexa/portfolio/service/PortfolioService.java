package org.oenexa.portfolio.service;

import org.oenexa.portfolio.dto.*;

import java.util.List;

public interface PortfolioService {
    PortfolioSummaryDto getPortfolioSummary(String userId);
    List<PositionDto> getPositions(String userId);
    PositionDto getPosition(String userId, String symbol);
    PositionDto recordTrade(RecordTradeLotRequest request);
    PortfolioPerformanceDto getPortfolioPerformance(String userId);
}
