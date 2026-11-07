package org.oenexa.portfolio.kafka;

import org.oenexa.portfolio.dto.PortfolioSummaryDto;
import org.oenexa.portfolio.dto.PositionDto;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("test")
@Primary
public class FakePortfolioEventPublisher implements PortfolioEventPublisher {

    private final List<String> publishedEvents = new ArrayList<>();

    @Override
    public void publishPortfolioUpdated(PortfolioSummaryDto summary) {
        publishedEvents.add("portfolio.updated:" + summary.userId() + ":" + summary.totalPortfolioValueUsd());
    }

    @Override
    public void publishPositionChanged(String userId, PositionDto position) {
        publishedEvents.add("portfolio.position.changed:" + userId + ":" + position.symbol());
    }

    public List<String> getPublishedEvents() {
        return List.copyOf(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
