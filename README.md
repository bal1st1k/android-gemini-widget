# Android Gemini Widget

Minimalist zero-dependency Android command assistant & home-screen widget powered by **Gemini Interactions API (function calling)**.

Built in pure Kotlin on the standard Android SDK (`HttpURLConnection`, `org.json`, `AndroidKeyStore`) with a flat monochrome UI and no Material bloat or third-party runtime libraries.

---

## Features (MVP)

- **`wake_laptop()`** — broadcasts a 102-byte UDP Wake-on-LAN magic packet (port `9`, broadcast `255.255.255.255`). Works only when the phone and laptop share the same Wi-Fi network and the laptop is in `suspend` (sleep), not fully powered off — Gemini reminds you of this caveat on every call.
- **`save_note(text)`** — saves quick text notes locally (`filesDir/notes.json`). Abstracted behind `NoteRepository` so the storage layer can easily be swapped for a remote backend (e.g., a Telegram bot).
- **4×1 Home-Screen Widget** — single-tap launcher opening the command screen directly with the input field focused.
- **Hardware-Backed Key Storage** — your Gemini API key is never hardcoded; it is encrypted with an AES-256-GCM key in `AndroidKeyStore` (`allowBackup="false"`).

---

## Architecture & Tech Stack

- **Platform:** Android (`minSdk 26`, `targetSdk 35`), Kotlin `2.0.21`, Java `17`
- **API:** Gemini Interactions API v1 (`POST /v1/interactions`), default model `gemini-4-hydrogen`
- **Package layout** (`app/src/main/java/com/bal1st1k/geminiwidget/`):
  - `gemini/` — `GeminiInteractionsClient`, `HttpTransport`, `AssistantPrompt`
  - `tools/` — `AssistantTool`, `ToolRegistry`, `WakeLaptopTool`, `SaveNoteTool`
  - `network/` — `WakeOnLan` (MAC parser and magic packet builder)
  - `notes/` — `NoteRepository`, `LocalNoteRepository`
  - `security/` — `SecureKeyStore` (`AndroidKeyStore` + AES-256-GCM)
  - `config/` — `AppConfig` (model, target MAC, broadcast IP, UDP port)
  - `ui/`, `widget/` — `MainActivity`, `SettingsActivity`, `AssistantWidgetProvider`

---

## Installation

1. Download `android-gemini-widget-v0.1.0.apk` from [Releases](../../releases).
2. Install it on an Android 8.0+ device (or run `adb install -r android-gemini-widget-v0.1.0.apk`).
3. Open **Settings**, paste your **Gemini API key** (and optionally update the laptop MAC address or model), and tap **Save**.
4. Optionally add the **Gemini Widget** 4×1 widget to your home screen.

---

## Building & Testing

Run JVM unit tests and build the debug APK:

```bash
./gradlew testDebugUnitTest assembleDebug
```

For a signed release APK, create a gitignored `keystore.properties` file in the repository root:

```properties
storeFile=keystore.jks
storePassword=your_store_password
keyAlias=geminiwidget
keyPassword=your_key_password
```

Then build:

```bash
./gradlew testDebugUnitTest assembleRelease
```

---

## Roadmap (Stage 2)

- Voice input support (the `Mic` button currently serves as a placeholder).
- Optional remote note backend (e.g., forwarding saved notes to a Telegram bot via `NoteRepository`).
