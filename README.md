# FitFuel Android 6.0 — source project

Android application using a native Activity, a bundled offline WebView interface (367 food entries, nine graphs, existing dark UI), native atomic JSON file storage and Android local notifications. No server, account, internet permission or browser required. Android 8.0+ (API 26), compile SDK 35, target SDK 34, Android Gradle Plugin 8.7.3, Gradle 8.9, Java 17. This is a hybrid Android app, not a rewrite in Compose or native widgets.

## Build using Android Studio
1. Extract this ZIP. Open the folder containing `settings.gradle` in Android Studio. Install SDK Platform 35 and Build Tools 34.0.0 via SDK Manager. Select a Gradle 8.9 distribution and JDK 17 (or compatible Android Studio JDK); sync the project. A Gradle wrapper is not bundled. If needed, install Gradle 8.9 and run `gradle wrapper --gradle-version 8.9` in the project directory.
2. Use Build > Build App Bundle(s) / APK(s) > Build APK(s), or run `gradle :app:assembleDebug` (or `gradlew.bat :app:assembleDebug` once the wrapper has been generated).
3. APK output: `app/build/outputs/apk/debug/app-debug.apk`. Copy to your Android phone and open it. Android may ask for permission to install unknown apps from your chosen file manager. Only install an APK you built/trust.
4. For updates, use the same application ID and same signing key. For long-term use, create a release signing key in Android Studio and retain it securely. Debug APKs from separate CI machines may use different keys; export data before reinstalling.

## Alternative: GitHub Actions
Create a private GitHub repository, upload the extracted project contents including `.github/workflows/android.yml`, commit to `main`, and use Actions > Build FitFuel Android APK > Run workflow (or the initial push). Download the `FitFuel-Android-APK` artifact after a successful run and extract its APK. This workflow is supplied but has not been executed here. Do not upload personal food logs, backups or signing secrets to the repository. A stable signing key is necessary for in-place upgrades.

## Reminders and records
- Each successful save writes the journal atomically to an app-private file. Browser cache clearing does not affect it. No automatic cloud backup is configured. Uninstalling or clearing FitFuel app data removes records. Export JSON regularly.
- Export existing FitFuel HTML data via Profile > Export backup, transfer the file to the phone, then use the Android app's Profile > Import backup. Existing food logs, weights and settings use the same schema. Import replaces existing records.
- The first weight entry requests Android notification permission where needed. Profile > Weight notifications can also enable/disable reminders or open notification settings.
- A one-shot local Android alarm is scheduled around 8 AM, seven calendar days after the latest dated weigh-in. New/edited/deleted weights or a restored backup recalculate the date. One notification per due date; overdue in-app reminder remains until a new weigh-in. Reboot, app update and time zone/time changes restore/recalculate pending alarms. Notification tap opens the weight dialog. No remote push service needed. Android battery restrictions can delay delivery, and force-stop can suppress notifications until the app is opened again. Calendar export remains available as a fallback where the original UI offers it.
- Source is not compiled or tested on an Android device here. Before relying on it, build and test storage across app restart, import/export, notification permission, a backdated weigh-in (seven or more days ago), notification tap, reboot and a new check-in.
- Restaurant nutrition values remain estimates; the original food database and profile logic are preserved.
