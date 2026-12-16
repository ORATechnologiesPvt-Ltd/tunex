# TASK.md — TUNEX

GOAL: Build a genuinely working native Android AI computer-use agent named TUNEX from `~/OK.txt` — Kotlin + Jetpack Compose, embedded Ktor server on 127.0.0.1:8787, Room/SQLite history, modular AI provider, MediaProjection + Accessibility screen understanding, safe observe-act-verify loop, voice, monochrome UI — and deliver an installable APK built on GitHub Actions.

SPEC: `~/OK.txt` (authoritative, 473 lines). Read it before changing scope.

PLAN / decisions taken (2026-12-16):
- Build target: full app in one implementation pass, ONE cloud build, then fix errors. No local Gradle on phone (user rule).
- Structure: single `:app` Gradle module with clean packages (core, ai, agent, vision, accessibility, actions, server, security, database, voice, permissions, feature/*). This mirrors the spec's module list without multi-module build fragility.
- Database: hand-written SQLiteOpenHelper (spec allows "Room / SQLite") — avoids KSP version-mismatch build failures.
- AI: one genuine end-to-end OpenAI-compatible adapter (vision + structured JSON). Provider presets that use this wire format (OpenAI, OpenRouter, DeepSeek, Qwen, Custom). Native Gemini/Anthropic adapters explicitly deferred, NOT faked. Key in Android Keystore-backed encrypted prefs.
- UI: spec-locked black/white monochrome + animated orb. No design preview gate (design fully prescribed in OK.txt; user prefers fast standard Android).
- minSdk 26, compileSdk/targetSdk 34, Kotlin 1.9.24 + Compose compiler 1.5.14 + Compose BOM 2024.06.00, Ktor 2.3.12, AGP 8.5.2, Gradle 8.7 on Actions.
- GitHub account verified: `ORATechnologiesPvt-Ltd` (token in ~/.git-credentials). Repo: `ORATechnologiesPvt-Ltd/tunex` (public).

## Steps

- [x] 1. Inspect workspace, credentials, GitHub identity; write TASK.md plan registry
- [x] 2. Scaffold Gradle/Kotlin/Compose project + GitHub Actions workflow
- [x] 3. Implement core/security/database (Keystore, SQLite history, models, states)
- [x] 4. Implement AI layer (OpenAI-compatible provider, structured actions, secure key)
- [x] 5. Implement vision + accessibility + actions engine with safety/approval
- [x] 6. Implement agent observe-act-verify loop, memory, error handling
- [x] 7. Implement Ktor localhost server + foreground service + WS events
- [x] 8. Implement voice (STT/TTS) + monochrome Compose UI (Home/Task/Settings/History)
- [x] 9. Wire manifest, permissions, resources, icon; build via GitHub Actions
- [x] 10. Fix build errors, verify APK dex strings, deliver link + honest status

## Key decisions / compatibility notes

- NONE of the agent's actions use root, hidden APIs, or shell execution — only public Android APIs (AccessibilityService, MediaProjection, PackageManager, intents).
- Safety gate: forbidden package list (bank/payment/wallet/password/authenticator), never type into password fields, never send/purchase/delete/call without explicit approval, stop on login/auth screens, treat on-screen text as untrusted data.
- Local server is bound to 127.0.0.1 only, no LAN exposure.
- Screenshot capture is on-demand only, never continuous.
- AI adapter verified against official OpenAI Chat Completions docs (2026-12-16): POST /chat/completions, base64 image_url data URL, response_format json_object.

RESULT (2026-12-16): GitHub Actions run 49777706421 = success (commit ec89f0e). Release `apk-7`, asset `app-debug.apk` (18,967,342 bytes). Dex verified: `chat/completions`, `WAITING_FOR_APPROVAL`, `127.0.0.1`, `requires_approval`, Keystore alias and safety strings all present.

Setup required on device before the agent can act: enable TUNEX Accessibility Service in Settings > Accessibility; grant screen-capture consent from Settings screen; grant microphone + notifications; enter API key/model in Settings.

NOW: Complete. User must install the APK and enable the two permissions.
