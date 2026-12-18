# Phone2PC – Smart Wireless Keyboard, Voice Typing & Image-to-Text Assistant

Phone2PC turns your Android phone into a secure wireless keyboard, multi-language voice microphone, and local OCR document scanner for your Windows PC. Anything you type, dictate, or scan on Android is transferred over encrypted WebSockets and inserted directly at your cursor position in Microsoft Word, Notepad, Excel, PowerPoint, Chrome, WhatsApp Desktop, or any Windows text field.

---

## Repository Structure

```text
Phone2PC/
├── app/                         # Android Kotlin + Jetpack Compose application (root Gradle project)
├── windows-desktop/             # Windows C# / .NET 8 WPF Desktop companion & Inno Setup installer
│   ├── Phone2PC.sln
│   ├── Phone2PC.Core/           # Cross-platform protocol, AES-256-GCM crypto, WebSocket & LAN server
│   ├── Phone2PC.Desktop/        # WPF dashboard, Win32 SendInput injector, QRCoder, System Tray
│   ├── Phone2PC.Core.Tests/     # xUnit tests for crypto, deduplication, and chunk reassembly
│   └── installer/Phone2PC.iss   # Inno Setup script producing Phone2PC-Setup.exe
├── shared-protocol/             # Shared v1 JSON + AES-256-GCM wire protocol specification
├── relay-server/                # Optional Node.js zero-knowledge WebSocket relay for different networks
└── .github/workflows/           # Cloud CI/CD workflows (Android APK + Windows Installer)
```

---

## Cloud Build & Download Using Only Your Android Phone (Chrome + GitHub)

You do **not** need Android Studio or Visual Studio on a PC to build installable binaries:

1. **Push to GitHub from Google AI Studio**: Use the **GitHub** button in AI Studio to push this repository to your GitHub account.
2. **Automatic Cloud Builds**:
   - Any changes under `app/` automatically trigger **Build Phone2PC Android APK** (`.github/workflows/build-android.yml`) on `ubuntu-latest`.
   - Any changes under `windows-desktop/` automatically trigger **Build Phone2PC Windows Installer** (`.github/workflows/build-windows.yml`) on `windows-latest`.
3. **Download Artifacts in Chrome on Android**:
   - Open your GitHub repository in Chrome -> tap **Actions** -> select the latest workflow run.
   - Scroll to **Artifacts**:
     - Download **`Phone2PC-Android-APK`**, unzip, and tap the `.apk` to install on Android.
     - Download **`Phone2PC-Windows-Installer`**, transfer/download `Phone2PC-Setup.exe` onto your Windows PC, and run the installer.
4. **Updating Later**: Edit code in AI Studio, push to GitHub, and GitHub Actions automatically rebuilds only the updated app(s) while preserving the repository history.

---

## Installation & Pairing Guide

### 1. Windows PC Setup
1. Run `Phone2PC-Setup.exe` on Windows 10/11 (64-bit) — `.NET 8` runtime is bundled in the self-contained build.
2. Launch **Phone2PC Desktop**. If Windows Defender Firewall prompts, allow access on **Private networks** (TCP port `49215`, UDP port `49216`).
3. Keep the QR code visible on the **Pair & Status** tab.

### 2. Android Setup
1. Install the Phone2PC `.apk` on your Android phone.
2. Open **Phone2PC**, tap **Scan PC QR**, grant Camera permission, and scan the QR code displayed on your Windows PC.
3. Both devices authenticate with the 32-char token and establish an **AES-256-GCM** encrypted WebSocket connection.

### 3. Different-Network Relay (Optional)
1. Deploy `relay-server/` (`npm install && npm start`) to any cloud host with TLS (`wss://your-host/ws`).
2. Enter the Relay URL in **Phone2PC Desktop -> Typing & Relay Settings** and click **Save Relay Config & Update QR**.
3. Re-scan the updated QR code (or save the Relay URL in Android **Settings**). The relay server forwards only encrypted envelopes and never sees plaintext.

---

## Testing Commands

- **Android Unit & Robolectric Tests**: `./gradlew :app:testDebugUnitTest`
- **Android Debug APK Build**: `./gradlew :app:assembleDebug`
- **Windows Core Unit Tests** (on Windows): `dotnet test windows-desktop/Phone2PC.Core.Tests/Phone2PC.Core.Tests.csproj`
- **Windows Publish** (on Windows): `dotnet publish windows-desktop/Phone2PC.Desktop/Phone2PC.Desktop.csproj -c Release -r win-x64 --self-contained true -o windows-desktop/publish`

---

## Troubleshooting

- **Text doesn't type into Task Manager or Administrator Command Prompt**: Windows UIPI security prevents non-elevated apps from sending input to elevated admin windows. Click inside standard apps like Microsoft Word, Notepad, Excel, Chrome, or WhatsApp Desktop.
- **Phone cannot find PC on Wi-Fi**: Ensure both devices are on the same subnet (disable AP/Guest Wi-Fi isolation) or enable the encrypted Relay mode.
- **Kannada / Urdu OCR**: First scan automatically downloads the compact offline `.traineddata` pack locally into app storage; English and Hindi (Devanagari) work immediately offline via bundled Google ML Kit models.
