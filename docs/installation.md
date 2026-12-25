# Installation instructions

1. Install Android Studio Ladybug or newer with JDK 17.
2. Open the project root directory.
3. Let Gradle sync the project dependencies.
4. Connect a physical Android 13+ device or configure an emulator.
5. Select `com.shreejewellers.app` as the application target.
6. Click Run to deploy the app.
7. Ensure the Android SDK Platform 35 is installed. The project requires `compileSdk` 35 and `minSdk` 33.

To run the JVM unit tests from Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
```

## Security note

This project is designed for local-only storage and encrypted backup protection. In production environments, test the app on real devices and verify the backup workflow before high-volume financial use.
