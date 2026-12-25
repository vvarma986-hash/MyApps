# Tests and verification

## Unit test coverage

The JVM unit tests include five financial-calculator tests in `FinancialCalculatorTest.kt` and three PIN-hashing tests in `AppPinHasherTest.kt`. They cover simple-interest rounding and elapsed days, gold valuation by purity, payment balance effects and reversal, invalid purity input, salted PIN verification, and invalid PIN format.

Run the suite from the repository root on Windows:

```powershell
.\gradlew.bat testDebugUnitTest
```

GitHub Actions also runs `testDebugUnitTest` when code is pushed to a `feature/**` branch and for pull requests targeting `main`. A passing unit-test job does not mean the app has passed device or production testing.

## Verification status in this workspace

The test command could not run here because no Android SDK is configured (`ANDROID_HOME` or `local.properties` is missing). This is an environment setup issue, not a reported test failure. Configure Android SDK Platform 35 and rerun the command before relying on local results. CI installs the SDK on its runner.

## Not covered by the current automated tests

- Android instrumentation/UI tests and physical-device or emulator smoke tests
- SQLCipher/Room persistence, migrations, and app restart behavior on a device
- Customer, loan, payment, and settlement user workflows
- End-to-end encrypted backup/restore on a physical device
- Notifications, messaging, reports, or PDF output
- Independent financial/accounting, privacy, security, or production-readiness review

Do not treat passing calculator unit tests or a successful APK build as production certification.
