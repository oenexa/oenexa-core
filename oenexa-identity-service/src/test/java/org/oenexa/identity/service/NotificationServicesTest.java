package org.oenexa.identity.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.identity.service.impl.ConsoleNotificationServiceImpl;
import org.oenexa.identity.service.impl.SendGridEmailService;
import org.oenexa.identity.service.impl.TwilioSmsService;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("NotificationServices BDD Test Suite")
public class NotificationServicesTest {

    @Test
    @DisplayName("Given ConsoleNotificationService, When sendEmailOtp and sendSmsOtp are invoked, Then OTP messages are processed and retrievable")
    void testConsoleNotificationService() {
        // Given: ConsoleNotificationService instance
        ConsoleNotificationServiceImpl consoleService = new ConsoleNotificationServiceImpl();

        // When & Then: methods execute cleanly and store last OTPs
        consoleService.sendEmailOtp("test@example.com", "123456");
        consoleService.sendSmsOtp("+1234567890", "654321");
        consoleService.sendEmailOtp(null, null);
        consoleService.sendSmsOtp(null, null);

        assertThat(consoleService.getLastEmailOtp("test@example.com")).isEqualTo("123456");
        assertThat(consoleService.getLastSmsOtp("+1234567890")).isEqualTo("654321");
    }

    @Test
    @DisplayName("Given SendGridEmailService, When sendEmailOtp and sendSmsOtp are invoked, Then email notifications are dispatched")
    void testSendGridEmailService() {
        // Given: SendGridEmailService instance
        SendGridEmailService sendGridService = new SendGridEmailService();

        // When & Then: dispatch succeeds
        sendGridService.sendEmailOtp("test@example.com", "123456");
        sendGridService.sendSmsOtp("+1234567890", "123456");
    }

    @Test
    @DisplayName("Given TwilioSmsService, When sendEmailOtp and sendSmsOtp are invoked, Then SMS notifications are dispatched")
    void testTwilioSmsService() {
        // Given: TwilioSmsService instance
        TwilioSmsService twilioService = new TwilioSmsService();

        // When & Then: dispatch succeeds
        twilioService.sendEmailOtp("test@example.com", "123456");
        twilioService.sendSmsOtp("+1234567890", "123456");
    }
}
