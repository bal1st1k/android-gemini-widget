# AI Assist

Minimalist, zero-dependency Android command assistant and `4×2` home-screen widget with multi-provider tool calling.

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(minSdk%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/oreo)
[![Zero Dependencies](https://img.shields.io/badge/Dependencies-Zero-0EA5E9)](app/build.gradle.kts)
[![Latest Release](https://img.shields.io/github/v/release/bal1st1k/android-gemini-widget?label=Release)](https://github.com/bal1st1k/android-gemini-widget/releases/latest)
[![Android CI](https://github.com/bal1st1k/android-gemini-widget/actions/workflows/build.yml/badge.svg)](https://github.com/bal1st1k/android-gemini-widget/actions/workflows/build.yml)

---

## Screenshots

<p align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/theme-console.png" width="260" alt="Console Theme & Tool Execution" /><br />
        <sub><b>Console Theme &amp; Tool Execution</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/settings-themes.png" width="260" alt="8-Theme Picker Grid & Day/Night Mode" /><br />
        <sub><b>8-Theme Grid &amp; Day/Night Mode</b></sub>
      </td>
    </tr>
    <tr>
      <td colspan="2" align="center">
        <img src="docs/screenshots/widget-4x2.png" width="536" alt="4x2 Home-Screen Widget" /><br />
        <sub><b>4×2 Home-Screen Widget (Quick Ask, Voice &amp; Notes)</b></sub>
      </td>
    </tr>
  </table>
</p>

---

## Key Features

- **Multi-Provider AI & Free Keys** — switch seamlessly between **Google Gemini** (`gemini-3.8-flash`, `gemini-3.5-flash-lite`, `gemini-3.6-flash`, `gemini-4-hydrogen`, `gemini-2.5-flash-lite`), **Groq** (`llama-3.3-70b-versatile`, `openai/gpt-oss-120b`, `openai/gpt-oss-20b`), **OpenRouter** (`openrouter/free` and `:free` models), or any **Custom OpenAI-compatible** endpoint (LM Studio, Ollama, vLLM). API keys are encrypted per provider in `AndroidKeyStore`, with an explicit **Response Language** selector (`Auto`, `English`, `Russian`, `Ukrainian`).
- **4×2 Home Widget + Floating Quick Ask & Voice** — tap **Ask** or **Mic** on the `4×2` home-screen widget to launch a translucent floating input overlay (`QuickAskActivity`) directly over your wallpaper without opening the main app. Replies render back inside the widget preview.
- **8 Customizable Themes & Day/Night Mode** — choose from `Console`, `AI Web`, `Minimal`, `Paper`, `Amber Phosphor`, `Blueprint`, `Sakura`, and `Noir` in a visual 2-column theme grid. Customize `Background`, `Surface`, `Text`, and `Accent` colors per theme, adjust widget opacity, toggle Day/Night instantly from the header, or automate switching via `Manual`, `System`, or `Schedule` (`20:00–07:00` default).
- **Smart Local Tool Calling (Zero-OAuth)** — executes on-device actions with no external cloud account sync:
  - **Notes**: save, search, and delete persistent local notes (`save_note`, `get_notes`, `delete_note`).
  - **Local Calendar**: read and create events via `CalendarContract` (`create_calendar_event`, `get_calendar_events`), with automatic timed-vs-timeless routing (dated/timed requests go to calendar or push alarms; undated tasks go to notes) and default filtering of subscribed read-only holiday calendars.
  - **Class Schedule & Exact Alarms**: parse weekly timetables with `ALL` / `ODD` / `EVEN` ISO week parity and trigger exact `AlarmManager` notifications before classes or for one-off reminders (`save_class_schedule`, `get_class_schedule`, `toggle_schedule_reminders`, `schedule_notification`).
  - **Weather**: current conditions and up to 16-day forecasts via **Open-Meteo** (`get_weather`, no API key required).
  - **Wake-on-LAN**: send 102-byte UDP magic packets on your local Wi-Fi network (`wake_laptop`).

---

## Quick Setup

1. **Install the APK**: download the latest signed APK from [GitHub Releases](https://github.com/bal1st1k/android-gemini-widget/releases/latest) and install it on Android 8.0+ (`minSdk 26`).
2. **Add a Free API Key (No Credit Card Required)**: open **Settings → AI & Keys**, pick a provider, and paste a key from:
   - [Google AI Studio](https://aistudio.google.com/apikey) — free Gemini Flash / Lite tier
   - [Groq Console](https://console.groq.com/keys) — free fast Llama / GPT-OSS inference
   - [OpenRouter](https://openrouter.ai/keys) — free `:free` model routing
   - Or select **Custom** to point at a local server (e.g., `http://192.168.1.100:1234/v1/chat/completions`) with no key needed.
3. **Add the 4×2 Widget**: long-press your home screen, add **AI Assist (4×2)**, and optionally adjust its transparency and style in **Settings → Appearance**.
4. **Permissions & OEM Background Settings**:
   - Grant **Calendar** and **Notifications** permissions when prompted, and allow **Alarms & reminders** (`SCHEDULE_EXACT_ALARM`) in **Settings → Schedule** for exact class/one-off alarms.
   - On aggressive OEM ROMs (such as **Vivo OriginOS**, Xiaomi HyperOS, or Samsung One UI), set AI Assist's battery usage to **Unrestricted / Don't optimize** and enable **Autostart** / background association so `AlarmManager` reminders and background widget Quick Ask requests are not throttled.

---

## Tools Reference

| Tool | Parameters | Description |
| :--- | :--- | :--- |
| `wake_laptop` | `—` | Sends a 102-byte UDP Wake-on-LAN magic packet over Wi-Fi to the configured MAC/broadcast address. |
| `save_note` | `text` | Saves a timeless note or idea locally (never used for dated/timed items). |
| `get_notes` | `query?` | Lists saved local notes, optionally filtered by keyword. |
| `delete_note` | `id?, query?` | Deletes a local note by ID or matching text query. |
| `create_calendar_event` | `title, start_iso, end_iso?, description?, all_day?, reminder_minutes?` | Inserts an event and alert reminder into the device's primary writable `CalendarContract` calendar. |
| `get_calendar_events` | `start_date_iso?, days?` | Queries upcoming `CalendarContract.Instances` (1–31 days), excluding subscribed holiday calendars by default. |
| `save_class_schedule` | `classes, remind_minutes_before?, enabled?` | Saves a weekly timetable (`day_of_week`, `start_time`, `end_time?`, `subject`, `room?`, `week_type`) and schedules alarms. |
| `get_class_schedule` | `day_of_week?` | Returns the stored timetable and next upcoming class. |
| `toggle_schedule_reminders` | `enabled, remind_minutes_before?` | Enables/disables class schedule alarms and updates lead minutes. |
| `schedule_notification` | `title, text, trigger_iso` | Schedules a one-off exact push notification via `AlarmManager`. |
| `get_weather` | `city?, days?` | Fetches current weather and 1–16 day forecast via Open-Meteo (defaults to configured city). |

---

## Architecture & Build from Source

Built purely in Kotlin on the standard Android SDK (`HttpURLConnection`, `org.json`, `AndroidKeyStore`, `CalendarContract`, `AlarmManager`, `RemoteViews`) with **zero third-party runtime dependencies**.

```text
app/src/main/java/com/bal1st1k/geminiwidget/
├── calendar/       # Local Android CalendarContract read/write + holiday filtering
├── config/         # AppConfig, AiProvider, ResponseLanguage, NightModePolicy, ThemeConfig
├── gemini/         # AssistantRunner, AssistantPrompt, GeminiInteractionsClient, OpenAiCompatibleClient
├── network/        # UDP Wake-on-LAN magic packet sender
├── notes/          # JSON-backed local NoteRepository
├── notifications/  # AlarmManager scheduler, AlarmReceiver, BootReceiver
├── schedule/       # Class timetable storage & ODD/EVEN ISO week calculator
├── security/       # AndroidKeyStore AES-GCM encrypted API key storage
├── tools/          # ToolRegistry + 11 AssistantTool implementations
├── ui/             # MainActivity, QuickAskActivity, SettingsActivity, ThemeApplier, ColorPickerDialog
├── weather/        # Open-Meteo geocoding and forecast HTTP client
└── widget/         # 4×2 AppWidgetProvider (RemoteViews layered corner/stroke rendering)
```

### Build & Test Commands

```bash
# Run JVM unit tests and build the debug APK
./gradlew testDebugUnitTest assembleDebug

# Build a signed release APK (requires gitignored keystore.properties in repo root)
./gradlew testDebugUnitTest assembleRelease
```
