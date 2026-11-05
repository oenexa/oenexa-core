package org.oenexa.compliance.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CaseTimelineEventType {
    CASE_CREATED("Case created in the compliance system"),
    OFFICER_ASSIGNED("Case assigned or reassigned to compliance officer"),
    STATUS_CHANGED("Case lifecycle status progressed"),
    NOTE_ADDED("Investigator investigation note added"),
    EVIDENCE_ATTACHED("Evidence asset secured in evidence locker"),
    SAR_LINKED("Regulatory SAR/STR filing linked to investigation"),
    DECISION_RECORDED("Formal compliance decision recorded");

    private final String description;
}
