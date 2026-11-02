package org.oenexa.identity.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.identity.service.NotificationService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Service
@Profile("!prod") // Use mock implementation except in production
@Slf4j
public class MockNotificationServiceImpl implements NotificationService {

    private final Map<String, String> lastEmailOtps = Collections.synchronizedMap(new HashMap<>());
    private final Map<String, String> lastSmsOtps = Collections.synchronizedMap(new HashMap<>());

    @Override
    public void sendEmailOtp(String email, String otp) {
        if (email != null) {
            lastEmailOtps.put(email, otp);
        }
        log.info("[MOCK] Sending Email OTP to {}: {}", email, otp);
    }

    @Override
    public void sendSmsOtp(String phoneNumber, String otp) {
        if (phoneNumber != null) {
            lastSmsOtps.put(phoneNumber, otp);
        }
        log.info("[MOCK] Sending SMS OTP to {}: {}", phoneNumber, otp);
    }

    public String getLastEmailOtp(String email) {
        return lastEmailOtps.get(email);
    }

    public String getLastSmsOtp(String phoneNumber) {
        return lastSmsOtps.get(phoneNumber);
    }
}
