<div align="center">

<img src="docs/images/logo.svg" width="88" height="88" alt="AI Assist logo" />

<h1>AI Assist</h1>

<p>
  A minimalist, zero-dependency Android AI assistant &amp; 4×2 home widget.<br />
  Your notes, class schedule, calendar, weather, and Wake-on-LAN — right on your home screen.
</p>

<p>
  <a href="https://github.com/bal1st1k/android-gemini-widget/releases/latest">
    <img src="https://img.shields.io/github/v/release/bal1st1k/android-gemini-widget?label=Download%20APK&color=22C55E" alt="Download Latest APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(minSdk%2026)-3DDC84?logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Dependencies-Zero-0EA5E9" alt="Zero Dependencies" />
  <img src="https://img.shields.io/badge/Providers-Gemini%20%C2%B7%20Groq%20%C2%B7%20OpenRouter-8B5CF6" alt="Providers: Gemini, Groq, OpenRouter" />
</p>

<p>
  <a href="#features">Features</a> &middot;
  <a href="#how-it-works">How it works</a> &middot;
  <a href="#tools">Tools</a> &middot;
  <a href="#install">Install</a> &middot;
  <a href="#privacy">Privacy</a> &middot;
  <a href="#build-from-source">Build</a>
</p>

<br />

<img src="docs/images/hero-showcase.png" alt="AI Assist studio showcase" width="100%" />

</div>

<p align="center">
  AI Assist turns natural language into real on-device actions without OAuth logins, cloud sync, or third-party SDK bloat. Written in pure Kotlin on the standard android SDK, it brings multi-provider AI function calling straight to your launcher.
</p>

---

## Features

### Eight looks, and Day/Night mode

<p align="center">
  <img src="docs/images/feature-themes.png" alt="Settings 8-theme visual picker and Day/Night controls" width="92%" />
</p>

Switch instantly between eight distinct visual styles — **Console**, **AI Web**, **Minimal**, **Paper**, **Amber Phosphor**, **Blueprint**, **Sakura**, and **Noir** — from a live two-column picker with an interactive in-app preview. Every theme adapts typography, geometry, borders, and `4×2` widget surfaces, supports custom hex overrides (`Background`, `Surface`, `Text`, `Accent`), per-style reset, and widget transparency, and switches between configurable **Day** (`Sakura` by default) and **Night** (`Noir` by default) themes via **Manual**, **Follow System**, or **Hourly Schedule** (default `20:00`–`07:00`) policies (plus a one-tap toggle in the header).

### Ask right over your home screen

<p align="center">
  <img src="docs/images/feature-widget.png" alt="4x2 Home Widget for Quick Ask and Voice" width="92%" />
</p>

Tap **Ask** or **Mic** on the `4×2` home-screen widget to open a translucent Quick Ask overlay directly above your keyboard or launch Android voice recognition without leaving your wallpaper, tap **Notes** to jump straight to your saved local notes tab, or tap the preview card to open the main chat workspace. Background tool calls run immediately and update the reply preview right inside the widget.

### Free multi-provider AI, no card required

Choose **Google Gemini** (`gemini-3.8-flash`, `gemini-3.5-flash-lite`, `gemini-3.6-flash`, `gemini-4-hydrogen`, `gemini-2.5-flash-lite`), **Groq** (`llama-3.3-70b-versatile`, `openai/gpt-oss-120b`, `openai/gpt-oss-20b`), **OpenRouter** (`openrouter/free`, `meta-llama/llama-3.3-70b-instruct:free`, `openai/gpt-oss-120b:free`, `nvidia/nemotron-3-super-120b-a12b:free`, `qwen/qwen3-coder:free`), or any **Custom OpenAI-compatible** endpoint (such as LM Studio or Ollama, with optional API key). Each provider preserves its own saved Model ID and encrypted API key, and **Settings → AI & Keys** includes a built-in Free API Keys guide alongside an explicit **Response Language** selector (`Auto`, `English`, `Russian`, `Ukrainian`).

---

## How it works

```mermaid
flowchart LR
    UI["4x2 Widget / App"] --> AI["AI Provider (Gemini / Groq / OpenRouter / Custom)"]
    AI --> Registry["Tool Registry"]
    Registry --> Actions["Device Actions (Schedule Alarms · Calendar · Notes · Open-Meteo · Wake-on-LAN)"]
```

Requests from the main app (which pairs a **Chat** tab with a **Notes** tab) or the floating Quick Ask overlay are dispatched to your selected AI provider with the device's current date, timezone, language rule, and 11 JSON tool schemas. When the model calls a function, `ToolRegistry` executes the action locally (or queries Open-Meteo for weather), returns structured JSON back to the model, and writes the final plain-text answer to both the UI and the `4×2` widget preview.

---

## Tools

| Tool | Parameters | What it does |
| :--- | :--- | :--- |
| `wake_laptop` | `—` | Checks Wi-Fi connectivity and broadcasts a 102-byte UDP Wake-on-LAN magic packet over local Wi-Fi. |
| `save_note` | `text` | Stores a timeless note locally (never used for dated or timed items). |
| `get_notes` | `query?` | Lists saved local notes newest-first, optionally filtered by keyword. |
| `delete_note` | `id?, query?` | Removes a saved note by ID or unique matching text. |
| `create_calendar_event` | `title, start_iso, end_iso?, description?, all_day?, reminder_minutes?` | Inserts an event and alert reminder into the device's writable `CalendarContract` calendar. |
| `get_calendar_events` | `start_date_iso?, days?` | Reads upcoming `CalendarContract.Instances` (1–31 days), excluding subscribed holiday calendars by default. |
| `save_class_schedule` | `classes, remind_minutes_before?, enabled?` | Saves a weekly timetable (`ALL` / `ODD` / `EVEN` ISO week parity) and schedules `AlarmManager` alerts. |
| `get_class_schedule` | `day_of_week?` | Returns the stored timetable, current ISO week parity, and next upcoming class. |
| `toggle_schedule_reminders` | `enabled, remind_minutes_before?` | Toggles class reminders and adjusts lead minutes (`0–180`). |
| `schedule_notification` | `title, text, trigger_iso` | Schedules a one-off exact push notification via `AlarmManager` (with inexact fallback if exact alarms are disallowed). |
| `get_weather` | `city?, days?` | Fetches current weather and 1–16 day forecast via Open-Meteo (defaults to the configured city, no API key needed). |

---

## Install

1. **Download the APK** from [GitHub Releases](https://github.com/bal1st1k/android-gemini-widget/releases/latest) (or from the `app-debug-apk` artifact built by GitHub Actions on `main`) and install it on Android 8.0+ (`minSdk 26`).
2. **Pick a provider & paste an API key** in **Settings → AI & Keys** (free keys without a credit card are available from [Google AI Studio](https://aistudio.google.com/apikey), [Groq Console](https://console.groq.com/keys), or [OpenRouter](https://openrouter.ai/keys); or use **Custom** for a local model server).
3. **Configure tool defaults** in **Settings → Tools**: set your laptop's MAC address, broadcast IP, and WoL UDP port, your default weather city (defaults to `Kyiv`), and whether read-only holiday calendars should be included in calendar queries.
4. **Add the `4×2` widget** from your launcher's widget drawer.
5. **Grant runtime permissions** for **Calendar** and **Notifications**, and configure **Class schedule reminders**, **Lead minutes**, or tap **Enable / Allow Alarms** in **Settings → Schedule** so exact reminders fire on time and restore automatically across reboots and timezone changes.
   > **Note for aggressive battery ROMs (Vivo OriginOS / Xiaomi MIUI & HyperOS):** set AI Assist's battery policy to **Unrestricted / Don't optimize** and allow background **Autostart / Associated startup** so `AlarmManager` class alerts and background Quick Ask turns are never delayed by the OS.

---

## Privacy

AI Assist runs **zero developer servers, zero analytics, and zero telemetry**.

- **API keys** are encrypted on-device per provider using an **AES-256-GCM** key stored inside `AndroidKeyStore`.
- **Notes and class schedules** stay locally in the app's private storage (while chat history is kept in memory for the current session); calendar events stay in your device's native `CalendarContract` provider.
- **Network traffic** leaves your phone directly to only the AI endpoint you configured (Gemini, Groq, OpenRouter, or your local server) and Open-Meteo (`geocoding-api.open-meteo.com` & `api.open-meteo.com`) when fetching weather.

---

## Build from source

AI Assist targets Android 15 (`compileSdk 35`, `targetSdk 35`, `minSdk 26`, JDK 17) and has **zero third-party runtime dependencies** (`app/build.gradle.kts` uses only JUnit 4 and `org.json` for JVM unit tests).

```text
app/src/main/java/com/bal1st1k/geminiwidget/
├── calendar/       # Local CalendarContract read/write & holiday calendar filter
├── config/         # AppConfig, AiProvider, ResponseLanguage, NightModePolicy, ThemeConfig
├── gemini/         # AssistantRunner, AssistantPrompt, HttpTransport, Gemini & OpenAI-compatible HTTP clients
├── network/        # UDP Wake-on-LAN magic packet sender
├── notes/          # NoteRepository & local JSON persistence
├── notifications/  # AlarmManager scheduler, AlarmReceiver, BootReceiver
├── schedule/       # Weekly timetable JSON storage & ODD/EVEN ISO week calculator
├── security/       # AndroidKeyStore AES-256-GCM API key storage
├── tools/          # ToolRegistry & 11 built-in AssistantTool implementations
├── ui/             # MainActivity, QuickAskActivity, SettingsActivity, ThemeApplier, ColorPickerDialog, VoiceInputHelper, WindowInsetsExt
├── weather/        # Open-Meteo geocoding & forecast client
└── widget/         # 4×2 AppWidgetProvider (RemoteViews fill/stroke rendering)
```

```bash
# Run JVM unit tests and build the debug APK
./gradlew testDebugUnitTest assembleDebug

# Build a signed release APK (requires a gitignored keystore.properties in the repo root)
./gradlew testDebugUnitTest assembleRelease
```
