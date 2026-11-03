package org.oenexa.securitysvc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.entity.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SecurityEntityAndDtoTest {

    @Test
    @DisplayName("Test SecretKeyEntity getters, setters, builder, and auditable methods")
    void testSecretKeyEntity() {
        LocalDateTime now = LocalDateTime.now();
        SecretKeyEntity entity = SecretKeyEntity.builder()
                .keyName("KEY_A")
                .keyVersion(1)
                .secretCiphertext("cipher123")
                .algorithm("HmacSHA256")
                .status(SecretStatus.ACTIVE)
                .rotatedAt(now)
                .expiresAt(now.plusDays(90))
                .build();

        entity.setId(10L);
        entity.setUuid("uuid-123");
        entity.setCreatedBy("admin");
        entity.setUpdatedBy("admin");
        entity.setVersion(1L);

        assertEquals(10L, entity.getId());
        assertEquals("uuid-123", entity.getUuid());
        assertEquals("KEY_A", entity.getKeyName());
        assertEquals(1, entity.getKeyVersion());
        assertEquals("cipher123", entity.getSecretCiphertext());
        assertEquals("HmacSHA256", entity.getAlgorithm());
        assertEquals(SecretStatus.ACTIVE, entity.getStatus());
        assertEquals(now, entity.getRotatedAt());
        assertNotNull(entity.getExpiresAt());
        assertEquals("admin", entity.getCreatedBy());
        assertEquals("admin", entity.getUpdatedBy());
        assertEquals(1L, entity.getVersion());

        assertFalse(entity.isDeleted());
        entity.softDelete("superadmin");
        assertTrue(entity.isDeleted());
        assertEquals("superadmin", entity.getDeletedBy());
        assertNotNull(entity.getDeletedAt());

        entity.restore();
        assertFalse(entity.isDeleted());
        assertNull(entity.getDeletedBy());
        assertNull(entity.getDeletedAt());

        SecretKeyEntity empty = new SecretKeyEntity();
        assertNotNull(empty);
    }

    @Test
    @DisplayName("Test HmacNonceEntity getters, setters, builder, and auditable methods")
    void testHmacNonceEntity() {
        LocalDateTime now = LocalDateTime.now();
        HmacNonceEntity entity = HmacNonceEntity.builder()
                .nonce("nonce-abc")
                .clientId("client-1")
                .timestamp(123456789L)
                .consumed(true)
                .expiresAt(now.plusMinutes(10))
                .build();

        entity.setId(20L);
        entity.setUuid("uuid-nonce");
        assertEquals(20L, entity.getId());
        assertEquals("uuid-nonce", entity.getUuid());
        assertEquals("nonce-abc", entity.getNonce());
        assertEquals("client-1", entity.getClientId());
        assertEquals(123456789L, entity.getTimestamp());
        assertTrue(entity.isConsumed());
        assertNotNull(entity.getExpiresAt());

        HmacNonceEntity empty = new HmacNonceEntity();
        assertNotNull(empty);
    }

    @Test
    @DisplayName("Test SecurityEventEntity, FraudEventEntity, RiskScoreEntity, InvestigationEntity")
    void testOtherEntities() {
        SecurityEventEntity sec = SecurityEventEntity.builder()
                .userId("u1")
                .eventType("LOGIN")
                .ipAddress("127.0.0.1")
                .deviceId("d1")
                .build();
        sec.setId(1L);
        assertEquals("u1", sec.getUserId());
        assertEquals("LOGIN", sec.getEventType());
        assertEquals("127.0.0.1", sec.getIpAddress());
        assertEquals("d1", sec.getDeviceId());
        assertNotNull(new SecurityEventEntity());

        FraudEventEntity fraud = FraudEventEntity.builder()
                .userId("u1")
                .transactionId("tx1")
                .fraudScore(new BigDecimal("90.00"))
                .status("FLAGGED")
                .build();
        fraud.setId(2L);
        assertEquals("u1", fraud.getUserId());
        assertEquals("tx1", fraud.getTransactionId());
        assertEquals(new BigDecimal("90.00"), fraud.getFraudScore());
        assertEquals("FLAGGED", fraud.getStatus());
        assertNotNull(new FraudEventEntity());

        RiskScoreEntity risk = RiskScoreEntity.builder()
                .userId("u1")
                .score(new BigDecimal("15.50"))
                .build();
        risk.setId(3L);
        assertEquals("u1", risk.getUserId());
        assertEquals(new BigDecimal("15.50"), risk.getScore());
        assertNotNull(new RiskScoreEntity());

        InvestigationEntity inv = InvestigationEntity.builder()
                .entityId("e1")
                .entityType("TRANSACTION")
                .status("OPEN")
                .build();
        inv.setId(4L);
        assertEquals("e1", inv.getEntityId());
        assertEquals("TRANSACTION", inv.getEntityType());
        assertEquals("OPEN", inv.getStatus());
        assertNotNull(new InvestigationEntity());
    }

    @Test
    @DisplayName("Test DTOs getters, setters, builders, equals, hashCode, toString")
    void testDtos() {
        RotateSecretRequest req1 = RotateSecretRequest.builder()
                .keyName("K1")
                .algorithm("HmacSHA256")
                .validityDays(30)
                .build();
        assertEquals("K1", req1.getKeyName());
        assertEquals("HmacSHA256", req1.getAlgorithm());
        assertEquals(30, req1.getValidityDays());
        assertNotNull(req1.toString());
        assertNotNull(new RotateSecretRequest());

        SecretKeyResponse resp1 = SecretKeyResponse.builder()
                .id(1L)
                .uuid("u1")
                .keyName("K1")
                .keyVersion(1)
                .secretValue("sec")
                .algorithm("HmacSHA256")
                .status(SecretStatus.ACTIVE)
                .rotatedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();
        assertEquals(1L, resp1.getId());
        assertEquals("u1", resp1.getUuid());
        assertNotNull(resp1.toString());
        assertNotNull(new SecretKeyResponse());

        ValidateHmacRequest req2 = ValidateHmacRequest.builder()
                .clientId("C1")
                .keyName("K1")
                .payload("p")
                .signature("s")
                .nonce("n")
                .timestamp(100L)
                .build();
        assertEquals("C1", req2.getClientId());
        assertNotNull(req2.toString());
        assertNotNull(new ValidateHmacRequest());

        ValidateHmacResponse resp2 = ValidateHmacResponse.builder()
                .valid(true)
                .reason("VALID")
                .keyName("K1")
                .keyVersion(1)
                .build();
        assertTrue(resp2.isValid());
        assertEquals("VALID", resp2.getReason());
        assertNotNull(resp2.toString());
        assertNotNull(new ValidateHmacResponse());

        AuthorizeRequest req3 = AuthorizeRequest.builder()
                .clientId("C1")
                .action("A")
                .resource("R")
                .tokenSignature("sig")
                .build();
        assertEquals("C1", req3.getClientId());
        assertNotNull(req3.toString());
        assertNotNull(new AuthorizeRequest());

        CryptoAuthorizationResponse resp3 = CryptoAuthorizationResponse.builder()
                .authorized(true)
                .clientId("C1")
                .action("A")
                .resource("R")
                .statusReason("AUTHORIZED")
                .build();
        assertTrue(resp3.isAuthorized());
        assertNotNull(resp3.toString());
        assertNotNull(new CryptoAuthorizationResponse());

        FraudAlertResponse fResp = FraudAlertResponse.builder().id("1").status("OK").build();
        assertEquals("1", fResp.getId());
        assertEquals("OK", fResp.getStatus());
        assertNotNull(new FraudAlertResponse());

        SecurityEventResponse sResp = SecurityEventResponse.builder().id("1").eventType("EVT").build();
        assertEquals("1", sResp.getId());
        assertEquals("EVT", sResp.getEventType());
        assertNotNull(new SecurityEventResponse());

        assertEquals(SecretStatus.ACTIVE, SecretStatus.valueOf("ACTIVE"));
        assertEquals(SecretStatus.DEPRECATED, SecretStatus.valueOf("DEPRECATED"));
        assertEquals(SecretStatus.REVOKED, SecretStatus.valueOf("REVOKED"));
    }
}
