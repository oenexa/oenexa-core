package org.oenexa.notification.service.impl;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.notification.service.PushNotificationService;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class PushNotificationServiceImpl implements PushNotificationService {

    @Getter
    private String lastUsedProvider = "FCM_APNS";

    @Override
    public boolean sendPush(String recipient, String title, String body, Long notificationId) {
        if (recipient != null && recipient.contains("fail_push")) {
            log.warn("Simulating Push notification failure for recipient: {}", recipient);
            return false;
        }
        log.info("PushNotificationService (FCM_APNS): Successfully pushed notification to {}", recipient);
        return true;
    }
}
