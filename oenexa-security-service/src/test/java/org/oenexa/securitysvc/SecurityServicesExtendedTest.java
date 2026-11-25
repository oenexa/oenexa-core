package org.oenexa.securitysvc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.securitysvc.entity.RiskScoreEntity;
import org.oenexa.securitysvc.kafka.consumer.SecurityEventConsumer;
import org.oenexa.securitysvc.repository.InvestigationRepository;
import org.oenexa.securitysvc.repository.RiskScoreRepository;
import org.oenexa.securitysvc.repository.fake.InMemoryFraudEventRepository;
import org.oenexa.securitysvc.repository.fake.InMemorySecurityEventRepository;
import org.oenexa.securitysvc.service.impl.DeviceFingerprintServiceImpl;
import org.oenexa.securitysvc.service.impl.FraudDetectionServiceImpl;
import org.oenexa.securitysvc.service.impl.ThreatAnalysisServiceImpl;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DeviceFingerprint, ThreatAnalysis & SecurityEventConsumer BDD Test Suite")
class SecurityServicesExtendedTest {

    @Test
    @DisplayName("Given device metadata, When hashing and evaluating risk, Then score reflects emulator/root telemetry")
    void testDeviceFingerprintService() {
        // Given
        DeviceFingerprintServiceImpl svc = new DeviceFingerprintServiceImpl();

        // When
        String hash = svc.computeFingerprintHash("dev-1", "Mozilla/5.0", "192.168.1.1");
        String nullDefaultsHash = svc.computeFingerprintHash("dev-1", null, null);
        int trustedScore = svc.evaluateDeviceRiskScore("dev-1", "Mozilla/5.0", true);
        int emulatorRootedScore = svc.evaluateDeviceRiskScore("rooted-emulator-01", "curl/8.0", false);
        int blankDeviceScore = svc.evaluateDeviceRiskScore("   ", "Mozilla/5.0", false);

        // Then
        assertEquals(64, hash.length());
        assertEquals(64, nullDefaultsHash.length());
        assertEquals(5, trustedScore);
        assertEquals(100, emulatorRootedScore);
        assertEquals(85, blankDeviceScore);
        assertThrows(IllegalArgumentException.class, () -> svc.computeFingerprintHash(null, "ua", "ip"));
        assertThrows(IllegalArgumentException.class, () -> svc.computeFingerprintHash("  ", "ua", "ip"));
    }

    @Test
    @DisplayName("Given high-risk security history and untrusted device, When assessUserThreatLevel runs, Then persist RiskScore and open Investigation")
    void testThreatAnalysisService() {
        // Given
        InMemorySecurityEventRepository eventRepo = new InMemorySecurityEventRepository();
        FraudDetectionServiceImpl fraudSvc = new FraudDetectionServiceImpl(new InMemoryFraudEventRepository(), eventRepo);
        fraudSvc.recordSecurityEvent("threat-u1", "MFA_FAILURE", "1.1.1.1", "dev");
        fraudSvc.recordSecurityEvent("threat-u1", "SUSPICIOUS_LOGIN", "1.1.1.2", "dev");

        List<org.oenexa.securitysvc.entity.RiskScoreEntity> scores = new ArrayList<>();
        List<org.oenexa.securitysvc.entity.InvestigationEntity> investigations = new ArrayList<>();

        RiskScoreRepository riskRepo = (RiskScoreRepository) Proxy.newProxyInstance(
                RiskScoreRepository.class.getClassLoader(),
                new Class<?>[]{RiskScoreRepository.class},
                (p, m, args) -> {
                    if ("save".equals(m.getName())) {
                        var e = (org.oenexa.securitysvc.entity.RiskScoreEntity) args[0];
                        scores.add(e);
                        return e;
                    }
                    return null;
                });
        InvestigationRepository invRepo = (InvestigationRepository) Proxy.newProxyInstance(
                InvestigationRepository.class.getClassLoader(),
                new Class<?>[]{InvestigationRepository.class},
                (p, m, args) -> {
                    if ("save".equals(m.getName())) {
                        var e = (org.oenexa.securitysvc.entity.InvestigationEntity) args[0];
                        investigations.add(e);
                        return e;
                    }
                    return null;
                });

        ThreatAnalysisServiceImpl threatSvc = new ThreatAnalysisServiceImpl(
                new DeviceFingerprintServiceImpl(), eventRepo, riskRepo, invRepo);

        // When
        RiskScoreEntity highRisk = threatSvc.assessUserThreatLevel("threat-u1", "rooted-1", "headless", false);
        RiskScoreEntity lowRisk = threatSvc.assessUserThreatLevel("clean-u2", "dev-ok", "Safari", true);

        // Then
        assertEquals(new BigDecimal("100.00"), highRisk.getScore());
        assertEquals(new BigDecimal("5.00"), lowRisk.getScore());
        assertEquals(2, scores.size());
        assertEquals(1, investigations.size());
        assertEquals("OPEN", investigations.getFirst().getStatus());
        assertThrows(IllegalArgumentException.class, () -> threatSvc.assessUserThreatLevel("  ", "d", "u", true));
    }

    @Test
    @DisplayName("Given inbound Kafka JSON security events, When SecurityEventConsumer receives messages, Then persist valid events and ignore invalid")
    void testSecurityEventConsumer() {
        // Given
        InMemorySecurityEventRepository eventRepo = new InMemorySecurityEventRepository();
        FraudDetectionServiceImpl fraudSvc = new FraudDetectionServiceImpl(new InMemoryFraudEventRepository(), eventRepo);
        SecurityEventConsumer consumer = new SecurityEventConsumer(fraudSvc);

        // When
        consumer.consumeSecurityEvent("{\"userId\":\"u-1\",\"eventType\":\"MFA_FAILURE\",\"ipAddress\":\"10.0.0.1\",\"deviceId\":\"d-1\"}");
        consumer.consumeSecurityEvent("{}");
        consumer.consumeSecurityEvent(null);
        consumer.consumeSecurityEvent("   ");
        consumer.consumeSecurityEvent("{malformed-json");

        // Then
        assertEquals(2, eventRepo.count());
    }
}
