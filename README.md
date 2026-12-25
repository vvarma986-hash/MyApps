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
- Room database migrations from version 1 through version 3, indexes, and screenshot/recent-app preview blocking
- Six-digit app PIN with optional strong biometric unlock, a five-minute inactivity lock, and temporary lockout after repeated incorrect PINs
- Forgotten-PIN reset after Android device-credential or biometric verification
- Password-based AES-GCM encrypted backup and restore, including integrity checks and a private pre-restore safety copy
- Customer details can be edited; customers can be archived and restored without removing loan history
- Customer and pledged-jewellery photo/PDF attachments stored in the SQLCipher-encrypted database and included in database backups
- Date-filtered ledger summaries with net reversals and CSV/PDF exports
- Scheduled local maturity notifications, plus consent-gated SMS/WhatsApp drafts with handoff history
- Ten JVM tests across financial calculations, PIN hashing, and ledger report summaries

## Known gaps

- Backup/restore has not had an end-to-end physical-device round-trip test; use test data and verify an export/restore before relying on it
- Internal safety copies have no user-facing recovery browser
- Actual/365 simple interest is the only supported calculation method, as selected; it may not match every contract
- Reports are operational summaries, not accounting reconciliation or statutory reports
- Historical gold valuation selection, configurable collateral-risk thresholds, and background risk checks
- PDF receipt/report rendering, reminder delivery, attachment backup round-trip, and messaging handoff need device testing
- UI, device install/update, and disaster-recovery tests; the new migration instrumentation test still needs to run
- Independent finance/accounting, privacy, security, and production-readiness review

The loan form accepts an **annual simple-interest rate** and uses actual elapsed days over a 365-day year, rounding each accrued interval to paise. This may not match your loan agreements or local requirements; verify contract rules with a qualified financial/accounting professional.

## Build and test

Requirements: Android Studio, Android SDK Platform 35, and JDK 17. On Windows PowerShell, run:

```powershell
.\gradlew.bat testDebugUnitTest
```

To build a release APK:

```powershell
.\gradlew.bat assembleRelease
```

GitHub Actions runs unit tests and assembles the debug app and instrumentation tests on feature-branch pushes and pull requests to `main`. Successful runs provide an installable debug APK artifact for 7 days. The local test command requires an installed Android SDK; see [the testing report](docs/testing-report.md) for what is and is not covered.

## Development workflow

`main` is the shared stable branch. Do not push feature work directly to it. This project keeps one working branch, `feature/app-improvements`: sync it from `main`, make and test changes there, push it, and open a pull request targeting `main`. See [the development workflow](docs/development-workflow.md) for the commands.

The initial project import has been merged into `main`. Follow [the development workflow](docs/development-workflow.md) for all future changes.

## Data safety

Create encrypted backups outside the phone regularly and keep the password separately. Uninstalling or clearing app data removes the device-protected database key and active records. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or device-level access.
