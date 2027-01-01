# NEXORA AI

**One AI. Every Possibility.**

Native Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Firebase Auth (Google Sign-In via Credential Manager)**, **Cloud Firestore**, and **YouTube Data API v3** (Stage 3: Creator Studio).

## Implemented Stages
### Stage 1: Foundation
- Custom adaptive launcher icon, animated splash screen with AI orb, dark/light themes (`Space Grotesk`, `Inter`, `JetBrains Mono`), and responsive 6-tab navigation (`Home`, `AI`, `Study`, `Studio`, `Tools`, `Profile`) + `Settings`.

### Stage 2: Functional Core
- **Google Sign-In Authentication:** Implemented via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` + `GetGoogleIdOption` auto sign-in) with auth-gated root navigation and `NonCancellable` sign-out.
- **Per-User Cloud Persistence (Firestore):** User workspace profile, theme/language settings, study chapter progress, timetable slots, tasks, habits, goals, notes, creator ideas/scripts, AI conversation metadata + message subcollections, and activity log sync in real time under `/users/{userId}/...`.
- **Hardened Security Rules:** Deployed `firestore.rules` enforcing owner-only reads/writes, schema validation, bounded lists, and immutable `createdAt`/`userId` fields, verified via `firestore.test.js` against the Firestore emulator.

### Stage 3: Creator Studio & YouTube Publishing
- **Script Workspace & Planner:** Shorts & Long Video pipeline (`Idea -> Scripting -> Filming -> Ready`), content calendar, shot-list notes, local non-AI starter templates, live word count & estimated spoken duration (`~130 wpm`), and thumbnail concept field.
- **YouTube OAuth & Channel Verification:** Explicit pre-OAuth consent dialog using `Identity.getAuthorizationClient(activity)` (`youtube.readonly` + `youtube.upload` scopes), keeping short-lived access tokens strictly in memory and displaying channel details only after real `channels?part=snippet,statistics&mine=true` API verification.
- **Video Upload & Approval Gate:** Zero-permission `PickVisualMedia(VideoOnly)` video selection, mandatory human pre-publish approval dialog, real resumable upload streaming progress via YouTube Data API v3, and Firestore-persisted upload history under `/users/{userId}/uploads/{uploadId}`.
- **Honest Disconnected States:** AI Assistant and live AI generation remain clearly marked disconnected until Stage 4.

## Build & Verification Commands
```bash
./gradlew :app:compileDebugKotlin
./gradlew assembleDebug
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## Download APK via GitHub Actions
The repository includes `.github/workflows/build-apk.yml`, which restores `debug.keystore` from `debug.keystore.base64` (preserving the registered Firebase & OAuth SHA-1) and builds the APK automatically on every push or manual run:
1. Push your changes to GitHub.
2. Open your repository's **Actions** tab → **Build Android APK** (or check **Releases** → **NEXORA AI (Latest APK)**).
3. Download **`NEXORA-AI-APK`** (contains `NEXORA-AI-debug.apk`).

Minimum Android SDK: API 24 (Android 7.0+) · Target SDK: 37.
