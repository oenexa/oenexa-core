# oenexa-notification-service — Notification delivery

**Module type** Java service

## Responsibility

Renders and records email, SMS and push notifications.

## How it works

1. sendNotification checks the request and renders a template or raw content. It creates a PENDING notification record.
2. The service dispatches through the channel-specific provider. A successful dispatch changes the record to SENT.
3. A failed dispatch changes the record to FAILED_DLQ and can create a dead-letter record. reprocessDlq provides a retry path.

## Dependencies and behavior

Uses the template engine, channel services, notification repository and dead-letter repository. A provider result determines the recorded dispatch outcome.

## Code references

- [NotificationServiceImpl.java](../../oenexa-notification-service/src/main/java/org/oenexa/notification/service/impl/NotificationServiceImpl.java)
- [NotificationController.java](../../oenexa-notification-service/src/main/java/org/oenexa/notification/controller/NotificationController.java)

[Module index](README.md)

