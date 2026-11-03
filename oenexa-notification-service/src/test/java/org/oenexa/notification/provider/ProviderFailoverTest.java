package org.oenexa.notification.provider;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Multi-Provider Failover Test Suite - Zero Mockito")
class ProviderFailoverTest {

    @Test
    @DisplayName("Given PrimaryEmailProvider, When valid email provided, Then return true with AWS_SES")
    void testPrimaryEmailProvider_Success() {
        PrimaryEmailProvider provider = new PrimaryEmailProvider();
        assertEquals("AWS_SES", provider.getProviderName());

        boolean result = provider.sendEmail("user@oenexa.org", "Subject", "Body");
        assertTrue(result);
    }

    @Test
    @DisplayName("Given PrimaryEmailProvider with simulateFailure or fail flag, When sending, Then return false")
    void testPrimaryEmailProvider_Failure() {
        PrimaryEmailProvider provider = new PrimaryEmailProvider();
        
        provider.setSimulateFailure(true);
        assertFalse(provider.sendEmail("user@oenexa.org", "Subject", "Body"));

        provider.setSimulateFailure(false);
        assertFalse(provider.sendEmail("fail_primary@oenexa.org", "Subject", "Body"));
    }

    @Test
    @DisplayName("Given FallbackEmailProvider, When valid email provided, Then return true with SENDGRID_BACKUP")
    void testFallbackEmailProvider_Success() {
        FallbackEmailProvider provider = new FallbackEmailProvider();
        assertEquals("SENDGRID_BACKUP", provider.getProviderName());

        boolean result = provider.sendEmail("user@oenexa.org", "Subject", "Body");
        assertTrue(result);
    }

    @Test
    @DisplayName("Given FallbackEmailProvider with simulateFailure or fail_all, When sending, Then return false")
    void testFallbackEmailProvider_Failure() {
        FallbackEmailProvider provider = new FallbackEmailProvider();

        provider.setSimulateFailure(true);
        assertFalse(provider.sendEmail("user@oenexa.org", "Subject", "Body"));

        provider.setSimulateFailure(false);
        assertFalse(provider.sendEmail("fail_all@oenexa.org", "Subject", "Body"));
    }

    @Test
    @DisplayName("Given PrimarySmsProvider, When valid phone provided, Then return true with TWILIO_SMS")
    void testPrimarySmsProvider_Success() {
        PrimarySmsProvider provider = new PrimarySmsProvider();
        assertEquals("TWILIO_SMS", provider.getProviderName());

        boolean result = provider.sendSms("+1234567890", "Test SMS");
        assertTrue(result);
    }

    @Test
    @DisplayName("Given PrimarySmsProvider with failure simulated, When sending, Then return false")
    void testPrimarySmsProvider_Failure() {
        PrimarySmsProvider provider = new PrimarySmsProvider();

        provider.setSimulateFailure(true);
        assertFalse(provider.sendSms("+1234567890", "Test SMS"));

        provider.setSimulateFailure(false);
        assertFalse(provider.sendSms("+1999999999", "Test SMS"));
    }

    @Test
    @DisplayName("Given FallbackSmsProvider, When valid phone provided, Then return true with INFOBIP_SMS")
    void testFallbackSmsProvider_Success() {
        FallbackSmsProvider provider = new FallbackSmsProvider();
        assertEquals("INFOBIP_SMS", provider.getProviderName());

        boolean result = provider.sendSms("+1234567890", "Test SMS");
        assertTrue(result);
    }

    @Test
    @DisplayName("Given FallbackSmsProvider with failure simulated, When sending, Then return false")
    void testFallbackSmsProvider_Failure() {
        FallbackSmsProvider provider = new FallbackSmsProvider();

        provider.setSimulateFailure(true);
        assertFalse(provider.sendSms("+1234567890", "Test SMS"));

        provider.setSimulateFailure(false);
        assertFalse(provider.sendSms("+1000000000", "Test SMS"));
    }
}
