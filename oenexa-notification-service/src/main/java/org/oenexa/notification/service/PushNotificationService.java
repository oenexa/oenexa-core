package org.oenexa.notification.service;

public interface PushNotificationService {
    boolean sendPush(String recipient, String title, String body, Long notificationId);
    String getLastUsedProvider();
}
