# Installation instructions

1. Install Android Studio Ladybug or newer with JDK 17.
2. Open the project root directory.
3. Let Gradle sync the project dependencies.
4. Connect a physical Android 13+ device or configure an emulator.
5. Select `com.shreejewellers.app` as the application target.
6. Click Run to deploy the app.
7. Ensure the Android SDK Platform 35 is installed. The project requires `compileSdk` 35 and `minSdk` 33.

## Install a debug APK on a phone

1. Build the debug package from the project root:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

2. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.
3. Copy it to the phone (for example, over USB in file-transfer mode) and open it from the phone's Files or Downloads app.
4. If Android requests permission, allow that file app to install unknown apps, then retry the APK.

This debug APK is intended for development and sideloading, not Play Store distribution. An existing installation signed with a different key may not accept it as an update. Back up the app's encrypted data before uninstalling any existing installation; uninstalling or clearing app data removes the local database key and active records.

To run the JVM unit tests from Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest
```

## Security note

This project is designed for local-only storage and encrypted backup protection. In production environments, test the app on real devices and verify the backup workflow before high-volume financial use.
