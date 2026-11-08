package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.entity.AuditableEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "kyc_profiles")
@Getter
@Setter
public class KycProfileEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycStatus status = KycStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_tier")
    private KycTier currentTier = KycTier.TIER_0_UNVERIFIED;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_level")
    private KycLevel kycLevel = KycLevel.LEVEL_1;

    @Enumerated(EnumType.STRING)
    @Column(name = "due_diligence_type")
    private DueDiligenceType dueDiligenceType = DueDiligenceType.CDD;

    @Column(name = "risk_score")
    private Integer riskScore = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band")
    private RiskBand riskBand = RiskBand.LOW_RISK;

    @Column(name = "trust_score")
    private Integer trustScore = 0;

    @Column(name = "review_required")
    private Boolean reviewRequired = false;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "provider_reference_id")
    private String providerReferenceId;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "next_re_kyc_date")
    private Instant nextReKycDate;

    @Column(name = "residential_address")
    private String residentialAddress;

    @Column(name = "city")
    private String city;

    @Column(name = "state")
    private String state;

    @Column(name = "postal_code")
    private String postalCode;

    @Column(name = "country")
    private String country;

    @Column(name = "nationality")
    private String nationality;

    @Column(name = "id_number")
    private String idNumber;

    @Column(name = "tax_id")
    private String taxId;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "full_legal_name")
    private String fullLegalName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "gender")
    private String gender;

    @Column(name = "id_type")
    private String idType;

    @Column(name = "id_document_number")
    private String idDocumentNumber;

    @Column(name = "id_issuing_country")
    private String idIssuingCountry;

    @Column(name = "id_expiration_date")
    private LocalDate idExpirationDate;

    @Column(name = "id_front_image_url", length = 500)
    private String idFrontImageUrl;

    @Column(name = "id_back_image_url", length = 500)
    private String idBackImageUrl;

    @Column(name = "selfie_image_url", length = 500)
    private String selfieImageUrl;

    @Column(name = "liveness_score")
    private Integer livenessScore = 0;

    @Column(name = "face_match_score")
    private Integer faceMatchScore = 0;

    @Column(name = "anti_spoofing_passed")
    private Boolean antiSpoofingPassed = false;

    @Column(name = "address_proof_url", length = 500)
    private String addressProofUrl;

    @Column(name = "address_proof_type")
    private String addressProofType;

    @Column(name = "sanctions_cleared")
    private Boolean sanctionsCleared = false;

    @Column(name = "pep_cleared")
    private Boolean pepCleared = false;

    @Column(name = "mrz_data")
    private String mrzData;

    @Column(name = "ocr_confidence")
    private Integer ocrConfidence = 0;

    public String resolveLegalName() {
        if (fullLegalName != null && !fullLegalName.trim().isEmpty()) {
            return fullLegalName.trim();
        }
        if (firstName != null && !firstName.trim().isEmpty()) {
            return (firstName + " " + (lastName != null ? lastName : "")).trim();
        }
        if (idNumber != null && !idNumber.trim().isEmpty()) {
            return idNumber.trim();
        }
        return userId != null ? userId.toString() : "UNKNOWN";
    }

    public KycProfileEntity() {
        super();
    }
}
