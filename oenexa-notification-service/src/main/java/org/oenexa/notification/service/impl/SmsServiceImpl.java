package org.oenexa.notification.service.impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.notification.entity.SmsLogEntity;
import org.oenexa.notification.provider.SmsProvider;
import org.oenexa.notification.repository.SmsLogRepository;
import org.oenexa.notification.service.SmsService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsServiceImpl implements SmsService {

    @Qualifier("primarySmsProvider")
    private final SmsProvider primarySmsProvider;

    @Qualifier("fallbackSmsProvider")
    private final SmsProvider fallbackSmsProvider;

    private final SmsLogRepository smsLogRepository;

    @Getter
    private String lastUsedProvider;

    public SmsServiceImpl() {
        this.primarySmsProvider = null;
        this.fallbackSmsProvider = null;
        this.smsLogRepository = null;
    }

    @Override
    public boolean sendSms(String phoneNumber, String message, Long notificationId) {
        log.info("Attempting SMS dispatch to: {}", phoneNumber);

        // 1. Primary provider attempt (Twilio)
        if (primarySmsProvider != null) {
            try {
                boolean primarySuccess = primarySmsProvider.sendSms(phoneNumber, message);
                if (primarySuccess) {
                    this.lastUsedProvider = primarySmsProvider.getProviderName();
                    saveLog(notificationId, phoneNumber, this.lastUsedProvider, "SENT");
                    return true;
                }
            } catch (Exception ex) {
                log.warn("Primary SMS provider [{}] threw exception: {}", 
                        primarySmsProvider.getProviderName(), ex.getMessage());
            }
        }

        // 2. Fallover to backup provider (Infobip)
        log.warn("Primary SMS provider failed. Initiating automated failover to secondary provider...");
        if (fallbackSmsProvider != null) {
            try {
                boolean fallbackSuccess = fallbackSmsProvider.sendSms(phoneNumber, message);
                if (fallbackSuccess) {
                    this.lastUsedProvider = fallbackSmsProvider.getProviderName();
                    saveLog(notificationId, phoneNumber, this.lastUsedProvider, "SENT");
                    return true;
                }
            } catch (Exception ex) {
                log.error("Fallback SMS provider [{}] threw exception: {}", 
                        fallbackSmsProvider.getProviderName(), ex.getMessage());
            }
            this.lastUsedProvider = fallbackSmsProvider.getProviderName();
        }

        // 3. Complete failure
        saveLog(notificationId, phoneNumber, this.lastUsedProvider, "FAILED");
        return false;
    }

    private void saveLog(Long notificationId, String phoneNumber, String provider, String status) {
        if (smsLogRepository != null) {
            try {
                SmsLogEntity logEntity = SmsLogEntity.builder()
                        .notificationId(notificationId)
                        .phoneNumber(phoneNumber)
                        .provider(provider != null ? provider : "UNKNOWN")
                        .status(status)
                        .build();
                smsLogRepository.save(logEntity);
            } catch (Exception ex) {
                log.error("Failed to persist SMS delivery log: {}", ex.getMessage());
            }
        }
    }
}
