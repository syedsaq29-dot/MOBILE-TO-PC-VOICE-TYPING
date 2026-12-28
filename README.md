# NEXVORA — Connect Beyond Limits.

**NEXVORA** turns your Android phone into a secure wireless smart keyboard, multi-language voice assistant, and offline OCR document scanner for your Windows PC. Anything you type, dictate, or scan on Android is transferred over AES-256-GCM encrypted WebSockets and inserted directly at your cursor position in Microsoft Word, Notepad, Excel, PowerPoint, Chrome, WhatsApp Desktop, or any Windows text field.

---

## Repository Structure

```text
NEXVORA/
├── app/                         # Android Kotlin + Jetpack Compose application (root Gradle project)
├── windows-desktop/             # Windows C# / .NET 8 WPF Desktop companion & Inno Setup installer
│   ├── Phone2PC.sln             # Solution file (internal namespaces preserved for compatibility)
│   ├── Phone2PC.Core/           # Cross-platform protocol, AES-256-GCM crypto, WebSocket & LAN server
│   ├── Phone2PC.Desktop/        # NEXVORA Desktop WPF UI, Win32 SendInput, QRCoder, System Tray
│   ├── Phone2PC.Core.Tests/     # xUnit tests for crypto, deduplication, and chunk reassembly
│   └── installer/Phone2PC.iss   # Inno Setup script producing NEXVORA-Setup.exe
├── shared-protocol/             # Shared v1 JSON + AES-256-GCM wire protocol specification
├── relay-server/                # Optional Node.js zero-knowledge WebSocket relay for different networks
└── .github/workflows/           # Cloud CI/CD workflows (Android APK + Windows Installer)
```

---

## Cloud Build & Download Using Only Your Android Phone (Chrome + GitHub)

You do **not** need Android Studio or Visual Studio on a PC to build installable binaries:

1. **Push to GitHub from Google AI Studio**: Use the **GitHub** button in AI Studio to push this repository to your GitHub account.
2. **Automatic Cloud Builds**:
   - Any changes under `app/` automatically trigger **Build NEXVORA Android APK** (`.github/workflows/build-android.yml`) on `ubuntu-latest`.
   - Any changes under `windows-desktop/` automatically trigger **Build NEXVORA Windows Installer** (`.github/workflows/build-windows.yml`) on `windows-latest`.
3. **Download Directly on Android (No Unzip Needed)**:
   - Open your GitHub repository in Chrome -> tap **Releases** -> **NEXVORA Latest Builds**.
   - Tap **`NEXVORA-Android.apk`** to download and install directly on Android, or **`NEXVORA-Setup.exe`** to install on Windows PC.
   - *(Alternatively, open **Actions** -> latest workflow run -> **Artifacts** to download the zipped `NEXVORA-Android-APK` or `NEXVORA-Windows-Installer`.)*

---

## Installation & Pairing Guide

### 1. Windows PC Setup
1. Run `NEXVORA-Setup.exe` on Windows 10/11 (64-bit) — `.NET 8` runtime is bundled in the self-contained build.
2. Launch **NEXVORA Desktop**. If Windows Defender Firewall prompts, allow access on **Private networks** (TCP port `49215`, UDP port `49216`).
3. Keep the QR code visible on **Dashboard & QR Pair**.

### 2. Android Setup
1. Install the **NEXVORA** `.apk` on your Android phone.
2. Open **NEXVORA**, tap **Scan PC QR**, grant Camera permission, and scan the QR code displayed on **NEXVORA Desktop**.
3. Both devices authenticate with the 32-char token and establish an **AES-256-GCM** encrypted WebSocket connection.

### 3. Mobile Data & PC Ethernet (Different Networks)
1. **First-time pairing**: Pair your phone and PC once using the QR code (no re-pairing needed afterward).
2. **Deploy your free private encrypted relay** (zero PC coding):
   - Go to [render.com](https://render.com) in Chrome -> **New** -> **Blueprint** -> select this GitHub repo (`render.yaml` configures `relay-server/` automatically), or deploy `relay-server/Dockerfile` on Railway / Fly.io.
   - Copy your deployed URL (e.g., `https://nexvora-relay.onrender.com` — the app auto-converts it to `wss://.../ws`).
3. **Enable once on PC**: Open **NEXVORA Desktop -> Security Settings**, paste the Relay URL, and click **Save Relay Config & Update QR**. Already-paired phones automatically receive the Relay URL over the encrypted connection, so switching between **Wi-Fi / Hotspot** and **Mobile Data ↔ PC Ethernet** works seamlessly without re-scanning the QR code. The relay server only forwards encrypted envelopes and never sees plaintext.

---

## Upgrade & Identifier Compatibility Note

When rebranding from **Phone2PC** to **NEXVORA**, internal identifiers and storage contracts were intentionally preserved to ensure zero-loss upgrades:
- **Android Application ID**: Kept as `com.aistudio.phone2pc.k7m4xp` so installing the NEXVORA APK upgrades existing installations without wiping Room history (`phone2pc.db`) or DataStore pairing keys (`phone2pc_settings`).
- **Windows Installer & Config**: Kept Inno Setup `AppId` (`{7B6F5C41-29D4-47E1-9E3E-44291F812345}`) for in-place upgrades; `ConfigStore` automatically migrates existing `%AppData%\Phone2PC\` config and history into `%AppData%\NEXVORA\`.
- **Wire Protocol**: Shared v1 JSON envelope, UDP discovery port `49216`, WebSocket port `49215`, and AES-256-GCM format remain 100% compatible.

---

## Testing Commands

- **Android Unit & Robolectric Tests**: `./gradlew :app:testDebugUnitTest`
- **Android Debug APK Build**: `./gradlew :app:assembleDebug`
- **Windows Core Unit Tests** (on Windows): `dotnet test windows-desktop/Phone2PC.Core.Tests/Phone2PC.Core.Tests.csproj`
- **Windows Publish** (on Windows): `dotnet publish windows-desktop/Phone2PC.Desktop/Phone2PC.Desktop.csproj -c Release -r win-x64 --self-contained true -o windows-desktop/publish`
