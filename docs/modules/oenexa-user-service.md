# oenexa-user-service — User profiles

**Module type** Java service

## Responsibility

Stores user profile details and preferences.

## How it works

1. UserServiceImpl looks up a profile by user ID through UserProfileRepository and raises a typed not-found exception when it is absent.
2. Profile updates copy the supplied name and address fields to the entity. Preference updates replace the stored preferences.
3. The service saves changes and maps the entity to UserProfileDto, including its recorded KYC level.

## Dependencies and behavior

Uses the profile repository and Spring transactions. The service returns a DTO rather than the persistence entity.

## Code references

- [UserServiceImpl.java](../../oenexa-user-service/src/main/java/org/oenexa/user/service/impl/UserServiceImpl.java)
- [UserController.java](../../oenexa-user-service/src/main/java/org/oenexa/user/controller/UserController.java)

[Module index](README.md)

