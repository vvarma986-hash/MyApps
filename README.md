# Shree Jewellers Gold Loan Manager

An offline-first Android app for customer, gold-loan, pledged jewellery, payment, and gold-rate records.

## Project status

This is an active prototype, not a production-certified financial system. Do not rely on it as the sole source of business records. Review [the security limitations](docs/security.md) and test backup recovery with dummy data on the intended device before entering real records.

## Current functionality

- Customer registration, persistent listing and name/mobile search
- Loan creation with multiple pledged jewellery items
- Manual historical gold-rate entry and latest-rate collateral estimate/risk warnings
- Loan disbursement, daily simple-interest accrual using actual elapsed days / actual-365
- Interest-only and principal payment entry with balance checks
- Append-only payment reversals with mandatory reason
- Full loan settlement entries and audit history
- Room/SQLCipher database; database key protected with Android Keystore-backed encrypted preferences
- Room database migration from version 1 to 2, indexes, and screenshot/recent-app preview blocking
- Six-digit app PIN with optional strong biometric unlock, a five-minute inactivity lock, and temporary lockout after repeated incorrect PINs
- Password-based AES-GCM encrypted backup and restore, including integrity checks and a private pre-restore safety copy
- Customer details can be edited; customers can be archived and restored without removing loan history
- Five financial calculator tests and three PIN hashing tests

## Known gaps

- Backup/restore has compile validation but not an end-to-end physical-device round-trip test; use test data and verify an export/restore before relying on it
- Internal safety copies have no user-facing recovery browser
- Customer photos/documents and encrypted attachment storage
- Historical gold valuation selection, configurable risk thresholds, notification/background risk checks
- Reminder calendar and notifications
- No PIN recovery if the PIN is forgotten and biometric unlock is unavailable
- PDF receipts, business-grade reports, CSV export/reconciliation
- SMS/WhatsApp consent/history and messaging
- Full date/rate/payment rule configuration, finance/accounting review, privacy/security review
- Instrumented database migration, device install, update and disaster-recovery tests

The loan form currently accepts an **annual simple-interest rate** and uses actual elapsed days over a 365-day year. This may not match your loan agreements or local requirements; verify contract rules with a qualified financial/accounting professional.

## Build and test

Requirements: Android Studio, Android SDK Platform 35, and JDK 17. On Windows PowerShell, run:

```powershell
.\gradlew.bat testDebugUnitTest
```

To build a release APK:

```powershell
.\gradlew.bat assembleRelease
```

GitHub Actions runs the unit tests on feature-branch pushes and pull requests to `main`. The local test command requires an installed Android SDK; see [the testing report](docs/testing-report.md) for what is and is not covered.

## Development workflow

`main` is the shared stable branch. Do not push feature work directly to it. Create a short-lived feature branch from the latest `main`, run tests, push the branch, and open a pull request targeting `main`. Use a separate feature branch for each task rather than reusing a permanent feature branch.

The initial project import has been merged into `main`. Follow [the development workflow](docs/development-workflow.md) for all future changes.

## Data safety

Create encrypted backups outside the phone regularly and keep the password separately. Uninstalling or clearing app data removes the device-protected database key and active records. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or device-level access.
