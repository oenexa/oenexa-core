package org.oenexa.notification.service;

public interface EmailService {
    boolean sendEmail(String recipient, String subject, String content, Long notificationId);
    String getLastUsedProvider();
}
