# One Percent (1% Battery)

A fast-paced, one-hand Android UI panic arcade game built with **Kotlin + Jetpack Compose**.

Your phone is stuck at **1% battery**. Survive as long as possible by fighting off battery-draining chaos:
- **Rogue Quick-Settings Toggles** (Wi-Fi, Bluetooth, Flashlight, 5G Hotspot) — tap to kill them.
- **Brightness Spikes** — drag the brightness slider back down before the screen glare drains you.
- **Chaos Notifications** — swipe left or right to dismiss before they stack up.
- **Spam Calls** — hit red Decline (don't accidentally answer!).
- **Fake System Update Traps** — tap *Later* (watch out when buttons swap at higher speeds!).
- **Clutch Power Boosts** — tap green floating boosts for emergency micro-charge.

## Tech Stack
- Kotlin 2.1 + Jetpack Compose (Material 3)
- Android SDK 35 (`minSdk 26`)
- Zero external assets (synthesized tones + native `VibrationEffect` haptics)

## Build & Install (PowerShell)
```powershell
cd C:\Users\franc\Desktop\one-percent

# First time only: download the Gradle 8.11.1 wrapper jar if not present
if (!(Test-Path "gradle\wrapper\gradle-wrapper.jar")) {
    Invoke-WebRequest -Uri "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper/gradle-wrapper.jar" -OutFile "gradle\wrapper\gradle-wrapper.jar"
}

# Build debug APK
.\gradlew.bat assembleDebug

# Install & launch on connected Android device / emulator
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.onepercent.game/.MainActivity
```
