package org.oenexa.notification.provider;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component("primarySmsProvider")
public class PrimarySmsProvider implements SmsProvider {

    @Setter
    private volatile boolean simulateFailure = false;

    @Override
    public String getProviderName() {
        return "TWILIO_SMS";
    }

    @Override
    public boolean sendSms(String phoneNumber, String message) {
        if (simulateFailure || (phoneNumber != null && phoneNumber.contains("999999"))) {
            log.warn("PrimarySmsProvider: Simulating delivery failure for phone {}", phoneNumber);
            return false;
        }
        log.info("PrimarySmsProvider (TWILIO_SMS): Successfully sent SMS to {}", phoneNumber);
        return true;
    }
}
