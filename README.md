# SHREE JEWELLERS – Gold Loan Manager

## Status: expanded test build, not production-certified

The current app is a local/offline Android application implementing core record entry and a growing set of financial workflows. **Do not use it as the sole source of business records until the remaining production controls are implemented and the recovery process is tested on the actual device.**

### Implemented

- Customer registration, persistent listing and name/mobile search
- Loan creation with multiple pledged jewellery items
- Manual historical gold-rate entry and latest-rate collateral estimate/risk warnings
- Loan disbursement, daily simple-interest accrual using actual elapsed days / actual-365
- Interest-only and principal payment entry with balance checks
- Append-only payment reversals with mandatory reason
- Full loan settlement entries and audit history
- Room/SQLCipher database; Android Keystore-protected database key
- Explicit Room migration 1→2, indexed queries, and screenshots/recent-app preview blocking
- Password-based AES-GCM encrypted export; restore validates password, checksum, SQLCipher integrity, and creates a private pre-restore safety copy
- Four financial calculation unit tests

### Still incomplete / not production-certified

- Backup/restore has compile validation but not an end-to-end physical-device round-trip test; use test data and verify an export/restore before relying on it
- Internal safety copies have no user-facing recovery browser
- Customer editing/archive, customer photos/documents and encrypted image storage
- Historical gold valuation selection, configurable risk thresholds, notification/background risk checks
- Reminder calendar and notifications
- PIN/biometric unlock, inactivity timeout
- PDF receipts, business-grade reports, CSV export/reconciliation
- SMS/WhatsApp consent/history and messaging
- Full date/rate/payment rule configuration, finance/accounting review, privacy/security review
- Instrumented database migration, device install, update and disaster-recovery tests

The loan form currently accepts an **annual simple-interest rate** and uses actual elapsed days over a 365-day year. This may not match your loan agreements or local requirements; verify contract rules with a qualified financial/accounting professional.

## Build

On Windows with Android SDK Platform 35:

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

The signed APK is written to `app\build\outputs\apk\release\app-release.apk`. The current release signing key is local to this workspace and must be kept backed up securely; replacing it prevents seamless app updates.

## Data safety

Create encrypted backups outside the phone regularly and keep the password separately. Uninstalling or clearing app data removes the device-protected database key and active records. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or device-level access.
