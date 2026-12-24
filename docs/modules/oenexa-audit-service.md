# oenexa-audit-service — Activity and audit records

**Module type** Java service

## Responsibility

Stores audit and activity records and returns their response models.

## How it works

1. recordAuditLog checks the event type and action, then uses the supplied correlation ID or creates one.
2. The service builds an audit record with its severity, status, entity references and details, then saves it when the repository is present.
3. recordActivityLog builds a separate activity record using the user, activity type, metadata and status.

## Dependencies and behavior

AuditServiceImpl uses separate audit and activity repositories. The no-argument constructor leaves repositories absent, so the returned model alone does not prove persistence.

## Code references

- [AuditServiceImpl.java](../../oenexa-audit-service/src/main/java/org/oenexa/audit/service/impl/AuditServiceImpl.java)
- [AuditController.java](../../oenexa-audit-service/src/main/java/org/oenexa/audit/controller/AuditController.java)

[Module index](README.md)

