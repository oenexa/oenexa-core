package org.oenexa.compliance.dto;

import java.time.LocalDateTime;

public record CaseTimelineEntryDto(
        String timelineId,
        String caseId,
        CaseTimelineEventType eventType,
        String actor,
        String oldValue,
        String newValue,
        String notes,
        String auditSignature,
        LocalDateTime timestamp
) {}
