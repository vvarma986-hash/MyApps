# Shree Jewellers Gold Loan Manager

An offline-first Android app for customer, gold-loan, pledged jewellery, payment, and gold-rate records.

## Project status

This is an active prototype, not a production-certified financial system. Do not rely on it as the sole source of business records. Review [the security limitations](docs/security.md) and test backup recovery with dummy data on the intended device before entering real records.

## Current functionality

- Customer registration, persistent listing, and search by name, mobile number, or customer ID
- Loan creation with multiple pledged jewellery items and inline customer creation
- Unique loan references, item photos, customer documents, and customer-wise loan history
- Loan search across cases by loan reference, customer name, phone, or customer ID
- Loan filters for status, registration date range, and principal amount; sorting by date, amount, customer, or due date
- Nine-option home hub, expandable navigation drawer, and clickable database-backed business overview
- Loan applications, approval, and explicit disbursement as separate workflow steps
- Fixed-30-day-month simple interest for new loans; existing loans retain their stored actual/365 method
- Percentage purity (1–100%), pure gold/silver rates, and separate market-value and loan-eligibility calculations
- Daily local-date gold/silver rate confirmation with encrypted setting storage and audit history
- Current-rate loan risk calculations, severity-sorted homepage alerts, and deduplicated local notifications
- Multiple jewellery and customer photos/PDF documents stored in the SQLCipher-encrypted database
- Combined payments allocated to interest first and then principal; paise snapshots and append-only correction entries
- Settlement requires confirmation of pledged-jewellery release
- Append-only payment reversals with mandatory reason
- Full loan settlement entries and audit history
- Room/SQLCipher database; database key protected with Android Keystore-backed encrypted preferences
- Room database migrations from version 1 through version 7, preserving legacy purity and valuation snapshots
- Six-digit app PIN with optional strong biometric unlock, a five-minute inactivity lock, and temporary lockout after repeated incorrect PINs
- Forgotten-PIN reset after Android device-credential or biometric verification
- Password-based AES-GCM encrypted backup and restore, including integrity checks and a private pre-restore safety copy
- Customer details can be edited; customers can be archived and restored without removing loan history
- Customer and pledged-jewellery photo/PDF attachments stored in the SQLCipher-encrypted database and included in database backups
- Date-filtered ledger summaries with net reversals and CSV/PDF exports
- Scheduled local maturity notifications, plus consent-gated SMS/WhatsApp drafts with handoff history
- Configurable business name, palettes, appearance, interest, loan eligibility, risk thresholds, reminder frequency, and editable message templates
- JVM tests for fixed-month interest, principal changes, payment allocation, percentage-based valuation, risk classifications, PIN hashing, and ledger summaries

See the [end-to-end user guide](docs/user-guide.md), [UI and workflow design](docs/ui-design.md), and [visual mockup](loan-app-ui-mockup.svg).

## Known gaps

- Backup/restore has not had an end-to-end physical-device round-trip test; use test data and verify an export/restore before relying on it
- Internal safety copies have no user-facing recovery browser
- Current risk uses today's confirmed metal rates and leaves each loan's original valuation snapshot unchanged; manual current-value refresh is recorded separately
- Jewellery records are accessed through loan cases rather than a standalone jewellery library
- SMS/WhatsApp sending remains manual and consent-gated; the app does not claim prepared drafts were delivered
- Reports are operational summaries, not accounting reconciliation or statutory reports
- PDF receipt/report rendering, reminder delivery, photo/document selection, and attachment backup round-trip need device testing
- Device smoke tests remain for rate confirmation, camera/document pickers, alerts, loan approval/disbursement, payment, receipts, and backup recovery
- UI, device install/update, and disaster-recovery tests; independent financial/accounting, privacy, security, and production-readiness review

New loan applications accept a **monthly simple-interest rate**: the first positive accrual interval charges at least one 30-day month, and later dated intervals accrue without compounding. Older loans retain their stored method. These rules may not match every agreement or local requirement; verify contract rules with a qualified financial/accounting professional.

New jewellery entries use a direct purity percentage. Their market value is stored separately from the eligible loan amount; the actual principal is prefilled from eligibility, and an above-eligibility principal requires a confirmed override reason. Legacy karat/per-mille values are preserved and converted only for display/current calculations.

## Build and test

Requirements: Android Studio, Android SDK Platform 35, and JDK 17. On Windows PowerShell, run:

```powershell
.\gradlew.bat testDebugUnitTest
```

To build a release APK:

```powershell
.\gradlew.bat assembleRelease
```

For direct phone installation during development, build the debug APK with
`.\gradlew.bat assembleDebug`. The file is written to
`app/build/outputs/apk/debug/app-debug.apk`; see [installation instructions](docs/installation.md)
for transfer and sideloading notes.

GitHub Actions runs unit tests and assembles the debug app and instrumentation tests on feature-branch pushes and pull requests to `main`. Successful runs provide an installable debug APK artifact for 7 days. The local test command requires an installed Android SDK; see [the testing report](docs/testing-report.md) for what is and is not covered.

## Development workflow

`main` is the shared stable branch. Do not push feature work directly to it. This project keeps one working branch, `feature/app-improvements`: sync it from `main`, make and test changes there, push it, and open a pull request targeting `main`. See [the development workflow](docs/development-workflow.md) for the commands.

The initial project import has been merged into `main`. Follow [the development workflow](docs/development-workflow.md) for all future changes.

## Data safety

Create encrypted backups outside the phone regularly and keep the password separately. Uninstalling or clearing app data removes the device-protected database key and active records. No software can guarantee absolute protection from device loss, factory reset, hardware failure, malware, or device-level access.
