# oenexa-admin-service — Administration and rollout status

**Module type** Java service

## Responsibility

Provides administrative views, operational status and launch compatibility information.

## How it works

1. AdminSystemServiceImpl stores the current operational controls in an AtomicReference and returns or replaces that status.
2. LaunchRolloutService tracks the current launch stage, rollout percentage and mobile version settings in process memory.
3. Its compatibility method compares a client version with the platform's minimum and latest versions and returns a compatibility response.

## Dependencies and behavior

The reviewed status and rollout objects are in memory. Their existence does not establish that another service has applied an operational control.

## Code references

- [AdminSystemServiceImpl.java](../../oenexa-admin-service/src/main/java/org/oenexa/admin/service/impl/AdminSystemServiceImpl.java)
- [LaunchRolloutService.java](../../oenexa-admin-service/src/main/java/org/oenexa/admin/service/LaunchRolloutService.java)

[Module index](README.md)

