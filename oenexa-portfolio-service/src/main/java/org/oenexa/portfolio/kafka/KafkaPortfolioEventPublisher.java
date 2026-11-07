package org.oenexa.portfolio.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.portfolio.dto.PortfolioSummaryDto;
import org.oenexa.portfolio.dto.PositionDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("!test")
public class KafkaPortfolioEventPublisher implements PortfolioEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaPortfolioEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaPortfolioEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishPortfolioUpdated(PortfolioSummaryDto summary) {
        publish(EventTopics.PORTFOLIO_UPDATED, summary.userId(), summary);
    }

    @Override
    public void publishPositionChanged(String userId, PositionDto position) {
        publish(EventTopics.PORTFOLIO_POSITION_CHANGED, userId, position);
    }

    private void publish(String eventType, String entityId, Object payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-portfolio-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_PORTFOLIO_EVENTS, entityId, message);
            log.info("Published {} event for entityId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
