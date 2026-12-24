# oenexa-common — Shared platform library

**Module type** Java library

## Responsibility

Provides common response models, domain constants, exceptions and event records used by Java services.

## How it works

1. API code can use the shared response and page types to return consistent structures. The global exception handler maps shared business exceptions to responses.
2. OenexaEventEnvelope.of creates an envelope with a schema version, event ID, timestamp and correlation and idempotency values. Missing correlation and idempotency values receive generated defaults.
3. PlatformEvent is a separate record with its own fields and factory. Consumers must check which event shape a producer actually sends.

## Dependencies and behavior

The library is imported by services. It does not itself run as a separate application. An envelope field alone does not enforce deduplication.

## Code references

- [OenexaEventEnvelope.java](../../oenexa-common/src/main/java/org/oenexa/common/event/OenexaEventEnvelope.java)
- [PlatformEvent.java](../../oenexa-common/src/main/java/org/oenexa/common/event/PlatformEvent.java)
- [GlobalExceptionHandler.java](../../oenexa-common/src/main/java/org/oenexa/common/exception/GlobalExceptionHandler.java)

[Module index](README.md)

