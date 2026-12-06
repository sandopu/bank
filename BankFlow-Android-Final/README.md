# BankFlow — Smart Offline SMS Personal Finance (Android)

## Build Final APK Automatically on GitHub Actions (No Android Studio Needed)
1. Unzip `BankFlow-Android-Final.zip` and upload all files/folders to the root of your GitHub repository (including `.github/workflows/build-apk.yml`, `gradle.properties`, `settings.gradle.kts`, `build.gradle.kts`, and `app/`).
2. Open the **Actions** tab in your GitHub repository.
3. Click **Build BankFlow Android APK** (it starts automatically on push, or click **Run workflow**).
4. Once green, scroll down to **Artifacts** and download **BankFlow-debug-apk** to get `app-debug.apk`.

## Important for Android 13 / 14 / 15 Sideloaded APKs
After installing `app-debug.apk` on your phone:
1. Open **Settings -> Apps -> BankFlow**.
2. Tap the **⋮** menu (top right) -> **Allow restricted settings** (if shown).
3. Open **BankFlow**, grant **SMS** and **Notifications** permissions, and tap **Scan Inbox** to import existing bank messages.

## Build Locally with Android Studio / CLI
```bash
gradle testDebugUnitTest assembleDebug
# APK output: app/build/outputs/apk/debug/app-debug.apk
```
