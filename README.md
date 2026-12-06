# AirMouse — Native Bluetooth HID Air Mouse & Presentation Remote

AirMouse turns an Android smartphone (Android 9 / API 28+) into a standard **Bluetooth HID Composite Mouse + Keyboard** for Windows 11 laptops.

No companion software, drivers, PowerShell scripts, admin rights, or Wi-Fi connection are required on the Windows 11 PC. Windows natively recognizes the phone via its inbox HID drivers (`hidclass.sys`, `mouhid.sys`, `kbdhid.sys`).

---

## Build the Installable APK Without Android Studio (GitHub Actions)

This repository includes `.github/workflows/build-apk.yml` pre-configured with JDK 17, Gradle 8.9, and the GitHub-hosted Android SDK:

1. Create a new repository on GitHub and push the contents of this `AirMouse-Android` folder (including `.github/workflows/build-apk.yml`).
2. Open the **Actions** tab in your GitHub repository — the **Build AirMouse APK** workflow runs automatically on push (or click **Run workflow**).
3. Once complete (~2 minutes), download **AirMouse-debug-apk** from the workflow **Artifacts** section, extract `app-debug.apk`, and install it on your Android 9+ phone.

---

## Build Instructions (Local Android Studio / Gradle)

1. Open this directory in **Android Studio** (Ladybug / Meerkat or newer) with JDK 17 configured.
2. Wait for Gradle sync (`compileSdk = 35`, `minSdk = 28`).
3. Run unit tests: `./gradlew testDebugUnitTest`
4. Build or install APK onto a physical Android device: `./gradlew installDebug`

---

## Windows 11 Pairing Instructions

1. Launch **AirMouse** on your Android phone and grant Bluetooth permissions when prompted.
2. Open the **Bluetooth** tab inside AirMouse and verify **HID App Registration: Registered**.
3. Tap **Make Discoverable** inside AirMouse (120 seconds).
4. On **Windows 11**: Open **Settings → Bluetooth & devices → Add device → Bluetooth**, select your phone, and confirm the PIN.
5. Tap **Connect** next to your Windows 11 PC in the AirMouse **Bluetooth** tab if Windows does not immediately open the HID input link after bonding.
