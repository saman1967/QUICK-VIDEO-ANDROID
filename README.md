# QUICK VIDEO Android

Android native app for one-touch front-camera video recording with microphone audio.

## Cloud build (no Android Studio required)
1. Open the repository on GitHub.
2. Select **Actions**.
3. Select **QUICK VIDEO Android APK**.
4. Press **Run workflow** on branch `main`.
5. When the run completes, open it and download the `QUICK_VIDEO_APK` artifact.

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Important Android limitations
Android requires visible foreground-service notification and camera/microphone privacy indicators. Android 14+ restricts starting camera/microphone foreground services from the background. Camera availability after screen lock and microphone behavior during phone calls vary by device, OS version, and manufacturer policy; uninterrupted recording through calls is not guaranteed. Use only with informed consent and in compliance with local law.
