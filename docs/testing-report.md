# Tests and verification

## Unit test coverage

The JVM unit tests include five financial-calculator tests in `FinancialCalculatorTest.kt`, three PIN-hashing tests in `AppPinHasherTest.kt`, and two ledger-report summary/export tests in `LedgerReportSummaryTest.kt`. They cover simple-interest rounding and elapsed days, gold valuation by purity, payment balance effects and reversal, invalid purity input, salted PIN verification, invalid PIN format, reversal netting, and CSV escaping/period labels.

Run the suite from the repository root on Windows:

```powershell
.\gradlew.bat testDebugUnitTest
```

Run the Room migration instrumentation test with an emulator or connected device:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

GitHub Actions runs `testDebugUnitTest`, assembles the debug app and compiles instrumentation tests when code is pushed to a `feature/**` branch and for pull requests targeting `main`. Successful runs publish an installable debug APK artifact for 7 days. Instrumentation tests are compiled, not automatically run on a device.

## Verification status in this workspace

The following checks passed locally with Android SDK Platform 35 for the current feature implementation:

- `testDebugUnitTest`: 10 tests passed; no failures, errors, or skipped tests.
- `connectedDebugAndroidTest`: the version 2-to-3 attachment migration test passed on an Android 35 emulator.
- `:app:compileDebugKotlin`: Kotlin compilation passed.
- `assembleDebug`: debug APK assembled successfully at `app/build/outputs/apk/debug/app-debug.apk`.
- `assembleDebugAndroidTest`: instrumentation-test APK compiled and assembled successfully.

The instrumentation test requires a running emulator or connected device; GitHub Actions currently compiles it but does not execute it.

## Not covered by the current automated tests

- Android UI tests and physical-device smoke tests
- SQLCipher/Room persistence and app restart behavior on a device
- Customer, loan, payment, and settlement user workflows
- End-to-end encrypted backup/restore on a physical device
- Reminder delivery, notification permissions, photo/document picker behavior, and attachment backup round-trip
- Consent, SMS/WhatsApp handoffs, report UI, PDF receipt/report output on a device
- Loan search/filter/sort, customer-wise history, editable app settings, and inline customer/item-photo creation on a device
- Independent financial/accounting, privacy, security, or production-readiness review

Do not treat passing calculator unit tests or a successful APK build as production certification.
