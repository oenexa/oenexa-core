package org.oenexa.notification.provider;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component("primaryEmailProvider")
public class PrimaryEmailProvider implements EmailProvider {

    @Setter
    private volatile boolean simulateFailure = false;

    @Override
    public String getProviderName() {
        return "AWS_SES";
    }

    @Override
    public boolean sendEmail(String recipient, String subject, String content) {
        if (simulateFailure || (recipient != null && recipient.contains("fail_primary"))) {
            log.warn("PrimaryEmailProvider: Simulating transmission failure for recipient {}", recipient);
            return false;
        }
        log.info("PrimaryEmailProvider (AWS_SES): Successfully dispatched email to {} with subject [{}]", recipient, subject);
        return true;
    }
}
