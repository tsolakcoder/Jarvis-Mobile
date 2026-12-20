# JARVIS Mobile — Native Android (Kotlin + Jetpack Compose)

A native Android implementation of **JARVIS Mobile** built with Kotlin 2.0, Jetpack Compose, Material 3, Coroutines/StateFlow, Room, WorkManager, Android Keystore (`EncryptedSharedPreferences`), BiometricPrompt, OkHttp, and Kotlinx Serialization.

## Project Structure

```
android/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── local.properties.example
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── res/
        │   │   ├── values/ (strings.xml, themes.xml)
        │   │   ├── values-el/ (strings.xml — Greek)
        │   │   └── xml/ (network_security_config.xml, file_paths.xml)
        │   └── java/com/jarvis/mobile/
        │       ├── JarvisApplication.kt
        │       ├── MainActivity.kt
        │       ├── core/
        │       │   ├── actions/ActionEngine.kt
        │       │   ├── agents/AgentScheduler.kt
        │       │   ├── ai/ (ToolRegistry.kt, LocalCommandEngine.kt, GeminiClient.kt, JarvisOrchestrator.kt)
        │       │   ├── database/JarvisDatabase.kt (Room)
        │       │   ├── di/AppContainer.kt
        │       │   ├── model/Models.kt
        │       │   ├── notifications/NotificationHelper.kt
        │       │   ├── permissions/PermissionManager.kt
        │       │   ├── security/SecureCredentialStore.kt
        │       │   └── voice/VoiceEngine.kt
        │       ├── integrations/
        │       │   ├── IntegrationCatalog.kt (110+ services)
        │       │   ├── android/AndroidController.kt
        │       │   └── research/PublicResearchClient.kt
        │       └── ui/
        │           ├── JarvisAppRoot.kt
        │           ├── JarvisViewModel.kt
        │           ├── components/ (ArcReactorCore.kt, ConfirmationDialog.kt)
        │           ├── screens/ (Home, Agents, Integrations, Activity, Settings, Onboarding)
        │           └── theme/Theme.kt
        └── test/java/com/jarvis/mobile/
            ├── ActionEngineTest.kt
            └── LocalCommandEngineTest.kt
```

## Build & Run in Android Studio

1. Open the `android/` directory in **Android Studio Ladybug (2024.2+)** or newer.
2. Copy `local.properties.example` to `local.properties` (Android Studio populates `sdk.dir` automatically).
3. Optionally set `JARVIS_BACKEND_URL=https://your-proxy.example.com` so Gemini API calls go through your secure backend proxy (never embed `GEMINI_API_KEY` inside an APK).
4. Let Gradle sync, then select an Android 8.0+ (API 26+) device or emulator and click **Run**.

### Command-line Build & Unit Tests

```bash
cd android
gradle testDebugUnitTest
gradle assembleDebug
```

## Permissions Guide

| Permission | Purpose | When Requested |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Public APIs (Open-Meteo, Wikipedia, arXiv, GitHub) and Gemini backend proxy | Normal install permission |
| `RECORD_AUDIO` | Push-to-talk voice commands (never records continuously) | Only when tapping the microphone button |
| `POST_NOTIFICATIONS` | Local reminders, timers, and agent completion notifications (Android 13+) | Only when requested in Settings |
| `CAMERA` | Optional; standard camera Intent opens system camera directly | Only if invoked |
| `SET_ALARM` | System timer creation via `AlarmClock.ACTION_SET_TIMER` | Normal permission |
| `USE_BIOMETRIC` | Optional app lock | Only when enabled in Settings |

## Security Rules Enforced

- Zero API keys or secrets hardcoded in Kotlin/Gradle sources.
- HTTPS enforced via `network_security_config.xml` (cleartext only on loopback `localhost`/`10.0.2.2`).
- `EncryptedSharedPreferences` backed by Android Keystore for backend URL, lock flag, and future OAuth tokens.
- Regex secret redactor blocks storing passwords/API keys in Room memory and strips them from Activity logs.
- Explicit user confirmation modal before HIGH-risk actions (and optional MEDIUM-risk actions).
- Safe URL scheme allowlist blocks `javascript:`, `file:`, `data:`, and `vbscript:` links.

## Feature Implementation Report

| Feature | Status |
|---|---|
| Kotlin / Jetpack Compose / Material 3 UI (5 sections + onboarding + Arc Reactor core) | Implemented (not compiled in this web container — build in Android Studio) |
| Local Command Engine (English + Greek, offline-ready) | Implemented (unit tests included in `LocalCommandEngineTest.kt`) |
| Central Action Engine with lifecycle, permissions, timeout, cancellation & confirmation | Implemented (unit tests included in `ActionEngineTest.kt`) |
| Native Android Controller (Intents, Battery, Audio, Alarm, Calendar draft, Share sheet, FileProvider) | Implemented |
| Room Database (memory, chat, reminders, tasks, redacted activity logs) | Implemented |
| Voice Engine (SpeechRecognizer + TextToSpeech, EN-US male preference + EL-GR) | Implemented |
| 110+ Integration Catalog across 11 categories with honest package/API detection | Implemented |
| Free Public Research APIs (Open-Meteo, Wikipedia, arXiv, GitHub) | Implemented |
| Gemini Cloud AI via secure backend proxy (`POST /api/gemini/chat`) | Requires backend proxy URL / `GEMINI_API_KEY` on server |
| Google Workspace OAuth (Gmail read, Calendar read, Drive, Docs, Tasks sync) | Requires OAuth 2.0 credentials on backend |
| Spotify playback control & third-party webhook automation | Requires API credentials / user webhook URLs |
| WorkManager scheduled agents & workflows | Implemented (subject to Android Doze limits) |
