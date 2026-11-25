package org.oenexa.notification.service.impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.notification.entity.EmailLogEntity;
import org.oenexa.notification.provider.EmailProvider;
import org.oenexa.notification.repository.EmailLogRepository;
import org.oenexa.notification.service.EmailService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    @Qualifier("primaryEmailProvider")
    private final EmailProvider primaryEmailProvider;

    @Qualifier("fallbackEmailProvider")
    private final EmailProvider fallbackEmailProvider;

    private final EmailLogRepository emailLogRepository;

    @Getter
    private String lastUsedProvider;

    public EmailServiceImpl() {
        this.primaryEmailProvider = null;
        this.fallbackEmailProvider = null;
        this.emailLogRepository = null;
    }

    @Override
    public boolean sendEmail(String recipient, String subject, String content, Long notificationId) {
        log.info("Attempting email dispatch to: {}", recipient);
        
        // 1. Primary provider attempt (AWS SES)
        if (primaryEmailProvider != null) {
            try {
                boolean primarySuccess = primaryEmailProvider.sendEmail(recipient, subject, content);
                if (primarySuccess) {
                    this.lastUsedProvider = primaryEmailProvider.getProviderName();
                    saveLog(notificationId, recipient, subject, this.lastUsedProvider, "SENT");
                    return true;
                }
            } catch (Exception ex) {
                log.warn("Primary email provider [{}] threw exception: {}", 
                        primaryEmailProvider.getProviderName(), ex.getMessage());
            }
        }

        // 2. Fall over to back up provider (SendGrid)
        log.warn("Primary email provider failed. Initiating automated failover to secondary provider...");
        if (fallbackEmailProvider != null) {
            try {
                boolean fallbackSuccess = fallbackEmailProvider.sendEmail(recipient, subject, content);
                if (fallbackSuccess) {
                    this.lastUsedProvider = fallbackEmailProvider.getProviderName();
                    saveLog(notificationId, recipient, subject, this.lastUsedProvider, "SENT");
                    return true;
                }
            } catch (Exception ex) {
                log.error("Fallback email provider [{}] threw exception: {}", 
                        fallbackEmailProvider.getProviderName(), ex.getMessage());
            }
            this.lastUsedProvider = fallbackEmailProvider.getProviderName();
        }

        // 3. Complete failure
        saveLog(notificationId, recipient, subject, this.lastUsedProvider, "FAILED");
        return false;
    }

    private void saveLog(Long notificationId, String recipient, String subject, String provider, String status) {
        if (emailLogRepository != null) {
            try {
                EmailLogEntity logEntity = EmailLogEntity.builder()
                        .notificationId(notificationId)
                        .recipientEmail(recipient)
                        .subject(subject)
                        .provider(provider != null ? provider : "UNKNOWN")
                        .status(status)
                        .build();
                emailLogRepository.save(logEntity);
            } catch (Exception ex) {
                log.error("Failed to persist email delivery log: {}", ex.getMessage());
            }
        }
    }
}
