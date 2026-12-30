# GOJO — Mobile-First Personal AI Assistant (Android)

Native Android implementation (Kotlin + Jetpack Compose) of the **GOJO** mobile specification.

## Architecture Overview

- **Identity & UX**: Mobile-first portrait & landscape Compose UI (`MainActivity`) + compact, dismissible summon sheet (`AssistActivity`). Zero permanent edge panels, zero AOD overlays, zero `SYSTEM_ALERT_WINDOW` bubbles.
- **Summoning**:
  - Android Default Digital Assistant candidate via `GojoVoiceInteractionService` + `GojoVoiceInteractionSessionService` (`RoleManager.ROLE_ASSISTANT` / `ACTION_VOICE_INPUT_SETTINGS`, verified before reporting active).
  - Quick Settings Tile (`GojoQuickSettingsTileService`).
  - App Shortcuts (`shortcuts.xml`) + Pinned Home-Screen Shortcut (`ShortcutManagerCompat`).
- **Hollow Purple Safe Mode & Resource Profiles**:
  - `ECO`, `BALANCED`, `PERFORMANCE`, `GAMING`, `HEAVY_TASK`, `HOLLOW_PURPLE`.
  - Reads real Android battery, battery-saver, thermal (`PowerManager.currentThermalStatus`), RAM (`ActivityManager`), storage (`StatFs`), audio routes (`AudioManager`), and optional user-granted Usage Access (`UsageStatsManager`).
  - Applies only safe, reversible GOJO-scoped optimizations (canceling deferrable GOJO sync jobs, suspending local preload, deferring non-urgent notifications, reducing GOJO UI motion) with thermal safety step-down to `ECO` under severe thermal load.
- **Voice & Multilingual NLP**:
  - `GojoCommandParser` supports English, Hindi (Devanagari), and Indian Hinglish.
  - `VoiceController` wraps Android `SpeechRecognizer` (partial transcripts) + `TextToSpeech` with immediate barge-in stop and echo cooldown.
  - `WakeWordManager` + `GojoWakeWordForegroundService` expose an honest wake-word state machine; continuous background keyword spotting is NOT claimed as verified until paired with an on-device KWS model and tested on physical hardware.
- **Storage & Security**:
  - Room (`GojoDatabase`) for conversation history, inspectable confirmed/unconfirmed memory, chronological activity audit logs, and WorkManager reminders (`ReminderWorker`).
  - Android Keystore (`AES/GCM/NoPadding`) via `SecureCredentialStore` for user-supplied AI provider API keys.
  - `OpenAiCompatibleProvider` (HTTPS-only, user-supplied endpoint & verified model ID) with automatic fallback to offline `LocalGojoEngine`.

## Build & Unit Tests

```bash
cd /home/antigravity/gojo-android
./gradlew testDebugUnitTest assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Install on Physical Device (e.g., Samsung Galaxy M14 5G)

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Honest Environment & Device Limitations

- Built and unit-tested in a headless Linux container without an attached Android device or emulator system image.
- Hardware/OS features (`GOJO-01`..`GOJO-14`)—including Samsung One UI assistant-role behavior, Samsung Gaming Hub / Game Booster intent detection, `SpeechRecognizer` / `TextToSpeech` audio quality, thermal callbacks, and battery drain—require verification on the physical Android phone.
