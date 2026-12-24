# oenexa-kyc-service — Customer verification records

**Module type** Java service

## Responsibility

Collects customer verification information and tracks its review status.

## How it works

1. getKycStatus obtains or creates a profile, loads its document records and maps the combined result.
2. submitKyc updates supplied profile fields, records source of funds and wealth information, sets the profile to IN_REVIEW and saves it.
3. Document upload delegates file storage to StorageService and saves a document record. Submission publishes a KYC_SUBMITTED event.

## Dependencies and behavior

The service delegates storage, mapping, evaluation and tier onboarding to separate collaborators. Submission alone is not an approval.

## Code references

- [KycServiceImpl.java](../../oenexa-kyc-service/src/main/java/org/oenexa/kyc/service/impl/KycServiceImpl.java)
- [KycController.java](../../oenexa-kyc-service/src/main/java/org/oenexa/kyc/controller/KycController.java)

[Module index](README.md)

