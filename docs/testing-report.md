# Tests and verification

## JVM test coverage

Unit tests cover fixed-30-day and legacy actual/365 calculations, repayment-date principal changes, interest-first combined payment allocation, gold/silver valuation, PIN hashing, and ledger summary/reversal behavior.

Run unit tests from the repository root on Windows:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Room migration tests cover migrations 2→3, 3→4, 4→5, and 5→6. Run them with an emulator or connected device:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

## Latest workspace verification

The following command completed successfully with Android SDK Platform 35:

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin
```

This confirms Kotlin compilation, the JVM unit suite, and compilation of the Android instrumentation tests. The migration tests were **not executed**: no emulator or connected Android device was available. A fresh APK build for this expanded redesign has not yet been verified.

## Not covered by automated verification

- Executed migration tests on a real emulator/device
- Android UI and physical-device smoke tests for navigation, approval/disbursement, valuation, payment allocation, and settlement
- End-to-end encrypted backup/restore and attachment round-trip
- Notification permission behavior, reminder delivery, and risk-alert deduplication
- Photo/document picker behavior and PDF receipt/report rendering on devices
- Receipt search and filter UI behavior; standalone jewellery library workflow
- Independent financial/accounting, privacy, security, and production-readiness review

Passing calculation tests or compiling a debug build is not financial, legal, privacy, or production certification.
