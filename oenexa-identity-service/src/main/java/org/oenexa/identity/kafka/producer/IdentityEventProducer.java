package org.oenexa.identity.kafka.producer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
@Slf4j
public class IdentityEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${oenexa.kafka.topics.user-registered:user.registered}")
    private String userRegisteredTopic = "user.registered";

    @Value("${oenexa.kafka.topics.user-login:user.login}")
    private String userLoginTopic = "user.login";

    @Autowired
    public IdentityEventProducer(@Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishUserRegistered(Long userId, String email, String phone) {
        if (kafkaTemplate != null) {
            try {
                Map<String, Object> payload = Map.of(
                        "userId", userId != null ? userId : 0L,
                        "email", email != null ? email : "",
                        "phone", phone != null ? phone : "",
                        "timestamp", System.currentTimeMillis()
                );
                kafkaTemplate.send(userRegisteredTopic, String.valueOf(userId), payload);
                log.info("Published user.registered event for userId={}", userId);
            } catch (Exception e) {
                log.warn("Failed to publish user.registered event: {}", e.getMessage());
            }
        }
    }

    public void publishUserLogin(Long userId, String ipAddress, String device, BigDecimal riskScore) {
        if (kafkaTemplate != null) {
            try {
                Map<String, Object> payload = Map.of(
                        "userId", userId != null ? userId : 0L,
                        "ip", ipAddress != null ? ipAddress : "unknown",
                        "device", device != null ? device : "unknown",
                        "riskScore", riskScore != null ? riskScore : BigDecimal.ZERO,
                        "timestamp", System.currentTimeMillis()
                );
                kafkaTemplate.send(userLoginTopic, String.valueOf(userId), payload);
                log.info("Published user.login event for userId={}", userId);
            } catch (Exception e) {
                log.warn("Failed to publish user.login event: {}", e.getMessage());
            }
        }
    }
}
