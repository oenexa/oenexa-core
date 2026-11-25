package org.oenexa.notification.provider;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component("fallbackSmsProvider")
public class FallbackSmsProvider implements SmsProvider {

    @Setter
    private volatile boolean simulateFailure = false;

    @Override
    public String getProviderName() {
        return "INFOBIP_SMS";
    }

    @Override
    public boolean sendSms(String phoneNumber, String message) {
        if (simulateFailure || (phoneNumber != null && phoneNumber.contains("000000"))) {
            log.error("FallbackSmsProvider: All SMS providers failed for phone {}", phoneNumber);
            return false;
        }
        log.info("FallbackSmsProvider (INFOBIP_SMS): Successfully sent failover SMS to {}", phoneNumber);
        return true;
    }
}
