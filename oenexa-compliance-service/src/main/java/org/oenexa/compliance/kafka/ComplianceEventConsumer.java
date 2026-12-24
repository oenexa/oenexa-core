package org.oenexa.compliance.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.event.EventTopics;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class ComplianceEventConsumer {

    private final TrustEngineService trustEngineService;

    @KafkaListener(topics = EventTopics.CUSTOMER_CREATED, groupId = "${oenexa.kafka.compliance.customer-group:compliance-customer-group}")
    public void handleCustomerCreated(Map<String, Object> event) {
        log.info("Received customer.created event: {}", event);
        Object customerIdObj = event.get("customerId");
        if (customerIdObj != null) {
            String customerId = customerIdObj.toString();
            trustEngineService.evaluateAndRecordTrust(new TrustScoreRequest(
                    customerId, 500, 500, 50, 50, 0, 500, 500
            ));
        }
    }
}
