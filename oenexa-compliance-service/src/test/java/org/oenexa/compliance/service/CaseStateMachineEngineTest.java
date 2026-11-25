package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.compliance.dto.CaseTimelineEventType;
import org.oenexa.compliance.dto.EvidenceType;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseStateMachineEngineTest {

    private CaseStateMachineEngine engine;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        engine = new CaseStateMachineEngine();
    }

    @Test
    @DisplayName("Given valid state transitions across full lifecycle, When validated, Then passes without exception")
    void testValidTransitions() {
        // OPEN -> ASSIGNED
        assertThat(engine.isValidTransition(ComplianceCaseStatus.OPEN, ComplianceCaseStatus.ASSIGNED)).isTrue();
        engine.validateTransition(ComplianceCaseStatus.OPEN, ComplianceCaseStatus.ASSIGNED);

        // ASSIGNED -> INVESTIGATING, OPEN
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ASSIGNED, ComplianceCaseStatus.INVESTIGATING)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ASSIGNED, ComplianceCaseStatus.OPEN)).isTrue();

        // INVESTIGATING -> ESCALATED, REVIEW, DECISION
        assertThat(engine.isValidTransition(ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.ESCALATED)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.REVIEW)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.DECISION)).isTrue();

        // ESCALATED -> REVIEW, INVESTIGATING
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ESCALATED, ComplianceCaseStatus.REVIEW)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ESCALATED, ComplianceCaseStatus.INVESTIGATING)).isTrue();

        // REVIEW -> DECISION, INVESTIGATING
        assertThat(engine.isValidTransition(ComplianceCaseStatus.REVIEW, ComplianceCaseStatus.DECISION)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.REVIEW, ComplianceCaseStatus.INVESTIGATING)).isTrue();

        // DECISION -> CLOSED, REVIEW
        assertThat(engine.isValidTransition(ComplianceCaseStatus.DECISION, ComplianceCaseStatus.CLOSED)).isTrue();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.DECISION, ComplianceCaseStatus.REVIEW)).isTrue();

        // CLOSED -> INVESTIGATING (Re-open)
        assertThat(engine.isValidTransition(ComplianceCaseStatus.CLOSED, ComplianceCaseStatus.INVESTIGATING)).isTrue();

        // Self-transitions
        for (ComplianceCaseStatus status : ComplianceCaseStatus.values()) {
            assertThat(engine.isValidTransition(status, status)).isTrue();
        }
    }

    @Test
    @DisplayName("Given invalid state transitions, When validated, Then IllegalStateException thrown")
    void testInvalidTransitions() {
        // OPEN -> CLOSED directly
        assertThat(engine.isValidTransition(ComplianceCaseStatus.OPEN, ComplianceCaseStatus.CLOSED)).isFalse();
        assertThatThrownBy(() -> engine.validateTransition(ComplianceCaseStatus.OPEN, ComplianceCaseStatus.CLOSED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Invalid case status transition from OPEN to CLOSED");

        // ASSIGNED -> CLOSED directly
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ASSIGNED, ComplianceCaseStatus.CLOSED)).isFalse();

        // INVESTIGATING -> CLOSED directly
        assertThat(engine.isValidTransition(ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.CLOSED)).isFalse();

        // ESCALATED -> CLOSED directly
        assertThat(engine.isValidTransition(ComplianceCaseStatus.ESCALATED, ComplianceCaseStatus.CLOSED)).isFalse();

        // CLOSED -> OPEN
        assertThat(engine.isValidTransition(ComplianceCaseStatus.CLOSED, ComplianceCaseStatus.OPEN)).isFalse();
    }

    @Test
    @DisplayName("Given null status parameters, When isValidTransition checked, Then returns false")
    void testNullTransitions() {
        assertThat(engine.isValidTransition(null, ComplianceCaseStatus.OPEN)).isFalse();
        assertThat(engine.isValidTransition(ComplianceCaseStatus.OPEN, null)).isFalse();
        assertThat(engine.isValidTransition(null, null)).isFalse();
    }

    @Test
    @DisplayName("Given computeSignature, When called with valid, blank, null, and invalid algorithms, Then handles correctly")
    void testComputeSignature() {
        String valid = engine.computeSignature("payload");
        assertThat(valid).isNotBlank();

        String blankAlgo = engine.computeSignature("payload", "   ");
        assertThat(blankAlgo).isNotBlank();

        String nullAlgo = engine.computeSignature("payload", null);
        assertThat(nullAlgo).isNotBlank();

        assertThatThrownBy(() -> engine.computeSignature("payload", "INVALID_ALGORITHM_XYZ"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Compliance HMAC signing failed");
        assertThatThrownBy(() -> engine.computeSignature(null, "HmacSHA256"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Given Case Enums, When accessed, Then all getters work")
    void testEnums() {
        for (EvidenceType type : EvidenceType.values()) {
            assertThat(type.getDescription()).isNotBlank();
        }
        for (CaseTimelineEventType type : CaseTimelineEventType.values()) {
            assertThat(type.getDescription()).isNotBlank();
        }
    }
}
