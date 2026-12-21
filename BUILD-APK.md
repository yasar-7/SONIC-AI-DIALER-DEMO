# Build SONIC Dialer Debug APK

This repository includes a GitHub Actions workflow at `.github/workflows/android.yml`.

- Push to `main` or `master`, or run it manually from **Actions**.
- The workflow installs JDK 17, Android SDK platform/build tools, and **Gradle 9.3.1** (matching `gradle/wrapper/gradle-wrapper.properties` and the Android Gradle Plugin version catalog).
- It creates a CI-only debug keystore, builds `:app:assembleDebug`, runs unit tests, and uploads the debug APK as `SONIC-DIALER-DEBUG-APK`.
- Download the APK from the completed workflow run's **Artifacts** section.

The APK is signed with a newly generated CI debug key. It is intended for fresh installation/testing and is not guaranteed to update an installation signed with a different key.
