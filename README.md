# AI Assist

Minimalist zero-dependency Android command assistant & `4×2` home-screen widget with multi-provider function calling (**Gemini**, **Groq**, **OpenRouter**, and **Custom OpenAI-compatible** endpoints).

Built in pure Kotlin on the standard Android SDK (`HttpURLConnection`, `org.json`, `AndroidKeyStore`, `CalendarContract`, `AlarmManager`) with no third-party runtime libraries.

---

## Features

- **Multi-Provider AI & Free Tiers** — switch between **Google Gemini** (Interactions API), **Groq**, **OpenRouter**, or any **Custom OpenAI-compatible** endpoint (LM Studio, Ollama, etc.), with built-in model presets and per-provider encrypted API keys.
- **Floating Quick Ask & Voice Input** — ask by text or Android speech recognition directly over your home screen from the `4×2` widget; answers appear right inside the widget.
- **Notes & Local Calendar** — save/read/delete notes (`save_note`, `get_notes`, `delete_note`), or automatically route dated/timed tasks into Android `CalendarContract` (`create_calendar_event`, `get_calendar_events`).
- **Class Schedule & Proactive Alarms** — parse weekly class timetables (with `ODD`/`EVEN` week parity) and trigger exact `AlarmManager` notifications before classes or for one-off reminders (`save_class_schedule`, `get_class_schedule`, `toggle_schedule_reminders`, `schedule_notification`).
- **Weather & Wake-on-LAN** — Open-Meteo current + multi-day forecast (`get_weather`) and 102-byte UDP Wake-on-LAN (`wake_laptop`).
- **Customizable Themes & Day/Night Mode** — 8 distinct layout styles (`Console`, `AI Web`, `Minimal`, `Paper`, `Amber Phosphor`, `Blueprint`, `Sakura`, `Noir`) selectable via a visual 2-column theme grid, with per-theme color overrides, widget opacity, quick Day/Night header toggle, and Manual / Follow System / Scheduled switching.

---

## Building & Testing

```bash
./gradlew testDebugUnitTest assembleDebug
```

For a signed release APK, configure a gitignored `keystore.properties` in the repository root and run:

```bash
./gradlew testDebugUnitTest assembleRelease
```
