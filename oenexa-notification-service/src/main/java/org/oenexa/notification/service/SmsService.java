package org.oenexa.notification.service;

public interface SmsService {
    boolean sendSms(String phoneNumber, String message, Long notificationId);
    String getLastUsedProvider();
}
