# oenexa-compliance-service — Compliance case workflow

**Module type** Java service

## Responsibility

Maintains compliance cases and their status timelines.

## How it works

1. createCase creates an OPEN case with a priority and reason, saves it, records a timeline entry and publishes a case-created event.
2. progressCase loads the case and asks CaseStateMachineEngine to validate the requested status transition.
3. The service updates the case fields and timestamp, saves the new state and records a timeline entry for the action.

## Dependencies and behavior

CaseManagementServiceImpl uses case, evidence and timeline repositories. Other compliance workflows have separate service classes and are outside this page's case-management trace.

## Code references

- [CaseManagementServiceImpl.java](../../oenexa-compliance-service/src/main/java/org/oenexa/compliance/service/impl/CaseManagementServiceImpl.java)
- [CaseStateMachineEngine.java](../../oenexa-compliance-service/src/main/java/org/oenexa/compliance/service/CaseStateMachineEngine.java)

[Module index](README.md)

