# Tests and verification

## JVM test coverage

Unit tests cover fixed-30-day and legacy actual/365 calculations, repayment-date principal changes, interest-first combined payment allocation, percentage-purity gold/silver market values, eligibility separation, legacy purity display conversion, same-day/next-local-day rate confirmation policy, current mixed-metal risk calculations at 90%/100%/above 100%, maturity reasons, PIN hashing, and ledger summary/reversal behavior.

Run unit tests from the repository root on Windows:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Room migration tests cover migrations 2→3 through 6→7, including preservation of legacy purity and original valuation fields. Run them with an emulator or connected device:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

## Latest workspace verification

The following command completed successfully with Android SDK Platform 35 after the percentage-purity, daily-rate, current-risk, attachment, and schema-v7 changes:

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:assembleDebug
```

This confirms Kotlin compilation, the JVM unit suite, compilation of the Android instrumentation tests, and debug APK assembly. The migration tests were **not executed** because no emulator or connected Android device was available. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Not covered by automated verification

- Executed migration tests on a real emulator/device
- Android UI and physical-device smoke tests for navigation, approval/disbursement, valuation, payment allocation, and settlement
- End-to-end encrypted backup/restore and attachment round-trip
- Notification permission behavior, immediate and periodic reminder delivery, and risk-alert deduplication on device
- Photo/document picker behavior and PDF receipt/report rendering on devices
- Receipt search and filter UI behavior; the app still uses existing loan screens rather than a standalone jewellery library
- Independent financial/accounting, privacy, security, and production-readiness review

Passing calculation tests or compiling a debug build is not financial, legal, privacy, or production certification.
