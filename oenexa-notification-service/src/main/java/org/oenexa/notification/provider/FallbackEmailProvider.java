package org.oenexa.notification.provider;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component("fallbackEmailProvider")
public class FallbackEmailProvider implements EmailProvider {

    @Setter
    private boolean simulateFailure = false;

    @Override
    public String getProviderName() {
        return "SENDGRID_BACKUP";
    }

    @Override
    public boolean sendEmail(String recipient, String subject, String content) {
        if (simulateFailure || (recipient != null && recipient.contains("fail_all"))) {
            log.error("FallbackEmailProvider: All email providers failed for recipient {}", recipient);
            return false;
        }
        log.info("FallbackEmailProvider (SENDGRID_BACKUP): Successfully dispatched failover email to {} with subject [{}]", recipient, subject);
        return true;
    }
}
