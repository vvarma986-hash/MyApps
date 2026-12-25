# Tests and verification

## Unit test coverage

The JVM unit tests include five financial-calculator tests in `FinancialCalculatorTest.kt`, three PIN-hashing tests in `AppPinHasherTest.kt`, and two ledger-report summary/export tests in `LedgerReportSummaryTest.kt`. They cover simple-interest rounding and elapsed days, gold valuation by purity, payment balance effects and reversal, invalid purity input, salted PIN verification, invalid PIN format, reversal netting, and CSV escaping/period labels.

Run the suite from the repository root on Windows:

```powershell
.\gradlew.bat testDebugUnitTest
```

GitHub Actions runs `testDebugUnitTest`, assembles the debug app and compiles instrumentation tests when code is pushed to a `feature/**` branch and for pull requests targeting `main`. Successful runs publish an installable debug APK artifact for 7 days. Instrumentation tests are compiled, not automatically run on a device.

## Verification status in this workspace

The test command could not run here because no Android SDK is configured (`ANDROID_HOME` or `local.properties` is missing). This is an environment setup issue, not a reported test failure. Configure Android SDK Platform 35 and rerun the command before relying on local results. CI installs the SDK on its runner.

An Android instrumentation test for the version 2-to-3 attachment migration is present in `AppDatabaseMigrationTest.kt`. It requires an emulator or connected device and has not yet been executed.

## Not covered by the current automated tests

- Android instrumentation/UI tests and physical-device or emulator smoke tests
- SQLCipher/Room persistence and app restart behavior on a device
- Customer, loan, payment, and settlement user workflows
- End-to-end encrypted backup/restore on a physical device
- Reminder delivery, notification permissions, camera/gallery import, and attachment backup round-trip
- Consent, SMS/WhatsApp handoffs, report UI, PDF receipt/report output on a device
- Independent financial/accounting, privacy, security, or production-readiness review

Do not treat passing calculator unit tests or a successful APK build as production certification.
