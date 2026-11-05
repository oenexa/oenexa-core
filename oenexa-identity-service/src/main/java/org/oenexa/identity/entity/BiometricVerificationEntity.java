package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "biometric_verifications", indexes = {
        @Index(name = "idx_bio_id", columnList = "verification_id", unique = true),
        @Index(name = "idx_bio_customer", columnList = "customer_id")
})
@Getter
@Setter
@NoArgsConstructor
public class BiometricVerificationEntity extends AuditableEntity {

    @Column(name = "verification_id", nullable = false, unique = true, length = 64)
    private String verificationId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "face_detected", nullable = false)
    private boolean faceDetected = true;

    @Column(name = "passive_liveness_passed", nullable = false)
    private boolean passiveLivenessPassed = false;

    @Column(name = "active_liveness_passed", nullable = false)
    private boolean activeLivenessPassed = false;

    @Column(name = "liveness_score", nullable = false)
    private int livenessScore = 0;

    @Column(name = "deepfake_detected", nullable = false)
    private boolean deepfakeDetected = false;

    @Column(name = "anti_spoofing_passed", nullable = false)
    private boolean antiSpoofingPassed = false;

    @Column(name = "face_match_score", nullable = false)
    private int faceMatchScore = 0;

    @Column(name = "face_match_success", nullable = false)
    private boolean faceMatchSuccess = false;

    @Column(name = "confidence_score", nullable = false)
    private int confidenceScore = 0;

    @Column(name = "status", nullable = false, length = 32)
    private String status = "PENDING";
}
