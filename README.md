# Darker Lite / دارکر لایت

## Build (no PC power needed)
1. Create a free GitHub account and a new repository, upload this whole folder.
2. Open the Actions tab, run "Build APK", then download the artifact DarkerLite-APK (app-debug.apk).
3. Install the APK on your phone.

Or open the folder in Android Studio and press Run.

## Permissions
- Dimming overlay: allow "Display over other apps" (inside the app).
- True dark mode / Extra dim: run once from a PC
  adb shell pm grant com.example.darkerlite android.permission.WRITE_SECURE_SETTINGS
