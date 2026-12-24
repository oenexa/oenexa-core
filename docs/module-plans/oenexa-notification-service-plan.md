# Module Development Plan: `oenexa-notification-service`

**Role:** Platform Service — Multi-Channel Email, SMS, Push & Webhook Delivery  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `NotificationController.java`
- **Services / Engines (10):** `NotificationServiceApplication.java`, `EmailService.java`, `NotificationService.java`, `PushNotificationService.java`, `SmsService.java`, `EmailServiceImpl.java`, `NotificationServiceImpl.java`, `PushNotificationServiceImpl.java`, `SmsServiceImpl.java`, `TemplateEngine.java`
- **Entities / Models (6):** 6 files
- **Database Migrations (0):** None yet
- **Test Files (14):** 14 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_notification_schema.sql` for delivery audit logs and retry queues.
2. [x] Add dynamic retry backoff and dead-letter topic routing (`NotificationRetryPolicyService`) for failed provider deliveries.
3. [x] Verify 100% JaCoCo coverage across notification channels (`jacocoTestCoverageVerification` **PASSED at 1.00**).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-notification-service:test :oenexa-notification-service:jacocoTestReport :oenexa-notification-service:jacocoTestCoverageVerification
```
