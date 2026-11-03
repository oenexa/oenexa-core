package org.oenexa.notification.provider;

public interface SmsProvider {
    String getProviderName();
    boolean sendSms(String phoneNumber, String message);
}
