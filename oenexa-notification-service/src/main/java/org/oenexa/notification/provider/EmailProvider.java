package org.oenexa.notification.provider;

public interface EmailProvider {
    String getProviderName();
    boolean sendEmail(String recipient, String subject, String content);
}
