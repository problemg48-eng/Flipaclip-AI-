# FLIPACLIP-AI — Complete Repository Bug & Issue Audit

**Date:** 2026-12-23  
**Workspace Audited:** Flipaclip AI Android project (`applicationId = "com.flipaclip.ai"`, `namespace = "com.example"`)  
**Source Access Note:** The full project source code in this workspace was inspected directly (35 Kotlin files, 10,698 lines, plus Gradle, manifest, XML resources, and GitHub Actions CI config). The external GitHub URL referenced in the pasted report (`problemg48-eng/Flipaclip-AI`) differed from the repository name used earlier for CI logs (`problemg48-eng/Flipaclip-AI-`, which has a trailing hyphen). No `.git` metadata or GitHub credentials exist inside this build container, so changes must be pushed to GitHub externally.

---

## 1. Audit Summary

| Audit Area | Status | Key Outcome |
| --- | --- | --- |
| Repository structure | Inspected | 35 Kotlin files (`10,698` LOC), Jetpack Compose + Material 3, Room, Android Keystore vault, OkHttp SSE streaming, MediaCodec MP4 + LZW GIF89a |
| UI & navigation bugs | Audited & Fixed | Fixed top-level backstack trap preventing switching from **My AI** / **Settings** / **Setup** to **Projects**; added delete confirmation on recent chats; restored 48dp copy button target |
| Database & data loss | Audited & Fixed | Fixed critical SQLite `INSERT OR REPLACE` (`OnConflictStrategy.REPLACE`) triggering `ON DELETE CASCADE` wipes on both `chat_messages` and `layers` |
| AI / API integration | Audited & Fixed | Fixed invisible Unicode bidi char (`U+200E`) Authorization header crash, stale stored-key UI label, `openThread` race, and `clearAllKeys()` status reset |
| Security & backups | Audited & Fixed | Hardened Zip Slip check + sanitized archive filenames; excluded Keystore-encrypted prefs from cloud backup / device transfer |
| Build & CI | Audited & Fixed | Fixed `Mp4Encoder.kt` `[WrongConstant]` lint error & audio track selection bug; upgraded `.github/workflows/build-apk.yml` to Node 24 actions + SDK 37 fallback + keystore decode |
| Runtime & memory leaks | Audited & Partially Fixed | Recycled replaced onion-skin bitmaps & cleared editor bitmaps in `onCleared()`; fixed `MediaExtractor` leak on null MIME; noted remaining drag/Canvas allocations |
| Dependencies & config | Inspected | Clean Kotlin/AGP/Room/Compose setup; no Firebase runtime dependency; `usesCleartextTraffic` retained intentionally for local Ollama/LM Studio endpoints |
| Test coverage | Expanded & Verified | Added 2 Room `ON DELETE CASCADE` regression tests + API-key sanitization test (9/9 unit & Robolectric tests passing) |
| Emulator / device QA | Unavailable | No Android emulator or ADB access exists in this build environment |

---

## 2. Verification Results (Latest Build)

Executed directly in this workspace after all fixes were applied:

- **Compile (`compile_applet`):** PASSED (`Build succeeded - the applet is compiled`)
- **Artifact:** `.build-outputs/app-debug.apk` (`23M`, SHA-256 `522c50dcfddb9aa550479d2e852639485b59c67b5b5d7d77fffd319a418e7b2e`)
- **Unit & Robolectric Tests (`./gradlew :app:testDebugUnitTest --no-daemon`):** PASSED (`BUILD SUCCESSFUL in 44s`, 0 failures, 0 errors, 0 skipped)
  - `com.example.ExampleRobolectricTest` — **8/8 passed**:
    1. `app name matches Flipaclip AI`
    2. `template generator produces real multi-frame layers`
    3. `flood fill actually updates bitmap pixels`
    4. `gif89a encoder self test passes`
    5. `updating chat thread meta preserves all chat messages` *(new regression test)*
    6. `sanitizeApiKey strips invisible bidi marks and whitespace` *(new regression test)*
    7. `updating frame order hold and thumbnail preserves all layers` *(new regression test)*
    8. `default providers include all requested AI services`
  - `com.example.ExampleUnitTest` — **1/1 passed**:
    1. `addition_isCorrect`
- **Android Lint (`lint_applet` / `:app:lintDebug`):** PASSED (`BUILD SUCCESSFUL in 1m 36s`, 0 errors)

---

## 3. Repository Structure Inventory

| Area | Files | Notes |
| --- | --- | --- |
| App entry & navigation | `MainActivity.kt` (377), `ui/navigation/Routes.kt` (17), `di/AppContainer.kt` (30) | Manual constructor DI, Compose Navigation |
| AI client & settings | `ai/MultiProviderAiClient.kt` (496), `data/security/ApiKeyVault.kt` (105), `data/repository/AiRepository.kt` (199) | OkHttp SSE streaming + EncryptedSharedPreferences/Keystore |
| Local database & prefs | `data/db/FlipaclipDatabase.kt` (149), `data/db/FlipaclipDaos.kt` (171), `data/model/Entities.kt` (144), `data/prefs/AppPreferencesStore.kt` (119) | Room + foreign keys with `ON DELETE CASCADE` |
| Project storage & templates | `data/repository/ProjectRepository.kt` (610), `data/storage/ProjectFileStore.kt` (204), `engine/TemplateGenerator.kt` (348) | Atomic PNG writes, `.fcai` ZIP export/import |
| Drawing & media engines | `engine/DrawingEngine.kt` (291), `engine/GifEncoder.kt` (369), `engine/Mp4Encoder.kt` (298), `engine/AudioWaveformExtractor.kt` (181) | Flood fill, LZW GIF89a, H.264 MediaCodec MP4, audio waveform |
| ViewModels | `ui/viewmodel/EditorViewModel.kt` (712), `ui/viewmodel/MyAiViewModel.kt` (332), `ui/viewmodel/SetupViewModel.kt` (135) | StateFlow-driven UI state |
| Screens & UI | `EditorScreen.kt` (1037), `MyAiScreens.kt` (743), `SettingsScreen.kt` (597), `CreateAndTemplatesScreens.kt` (537), `EditorSheets.kt` (488), `HomeScreen.kt` (430), `StudioComponents.kt` (426), `SplashAndSetupScreens.kt` (360), `ProjectsScreen.kt` (356) | Material 3 Compose studio screens |
| Theme | `ui/theme/Color.kt` (37), `Theme.kt` (105), `Type.kt` (107) | Bundled local fonts (`jetbrains_mono.ttf`, `plus_jakarta_sans.ttf`, `space_grotesk.ttf`) |
| Tests | `ExampleRobolectricTest.kt` (150), `ExampleUnitTest.kt` (16), `ExampleInstrumentedTest.kt` (22) | Local JVM + Robolectric tests (no emulator needed) |
| CI & backup config | `.github/workflows/build-apk.yml`, `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` | GitHub Actions APK build + backup exclusions |

---

## 4. Prioritized Bug & Issue List

### P0 — Critical (Data Loss & Navigation Blockers)

1. **SQLite `INSERT OR REPLACE` wiped all chat messages on send/reply** — **FIXED**
   - **Files:** `FlipaclipDaos.kt` (`ChatDao`), `AiRepository.kt` (`createThread`, `saveMessage`), `Entities.kt` (`ChatMessageEntity` FK `ON DELETE CASCADE`)
   - **User Report:** *"I connect ai / Go chat he build / He responds / Then DELETE CHAT"*
   - **Root Cause:** `saveMessage()` called `chatDao.upsertThread(...)` using `OnConflictStrategy.REPLACE`. In SQLite, `INSERT OR REPLACE` deletes the conflicting parent `chat_threads` row and re-inserts it, which triggered `ON DELETE CASCADE` and deleted every `chat_messages` row in that thread.
   - **Fix:** Added `ChatDao.insertThread` (`OnConflictStrategy.ABORT`) and `ChatDao.updateThreadMeta(threadId, title, updatedAt)` (`UPDATE` statement). Updated `AiRepository.saveMessage` and `createThread` to avoid `REPLACE`.
   - **Regression Test:** `updating chat thread meta preserves all chat messages` (passed).

2. **SQLite `INSERT OR REPLACE` wiped all frame layers on frame updates** — **FIXED**
   - **Files:** `FlipaclipDaos.kt` (`FrameDao`), `ProjectRepository.kt` (`addFrame`, `duplicateFrame`, `deleteFrame`, `moveFrame`, `updateFrameHold`, `refreshFrameThumbnail`), `Entities.kt` (`LayerEntity` FK `ON DELETE CASCADE`)
   - **Root Cause:** Same SQLite pattern on `frames`: calling `frameDao.upsert` / `frameDao.upsertAll` on existing frame rows deleted and re-inserted them, cascade-deleting their child `layers` rows.
   - **Fix:** Added `FrameDao.insert`, `insertAll`, `update`, `updateOrder`, `updateHold`, and `updateThumbnail`. Updated `ProjectRepository` to insert only new frames and use targeted `UPDATE` statements for existing frames.
   - **Regression Test:** `updating frame order hold and thumbnail preserves all layers` (passed).
   - **Note on `ProjectDao.upsert`:** `FlipaclipDaos.kt:32` still uses `upsert` for `ProjectEntity`, which is currently called only for brand-new UUID projects (`createProject`, `createFromTemplate`, `duplicateProject`, `importBackupArchive`), while edits use `update`/`updateSummary`/`updateStatus`.

3. **Top-level navigation backstack trap blocked switching to Projects** — **FIXED**
   - **Files:** `MainActivity.kt`
   - **User Report:** *"I GO MY AI PAGE THEN I PROJECT / I NOT GO"*
   - **Root Cause:** Navigating `SETUP -> SETTINGS` popped `SETUP` inclusively without `HOME` in the backstack, and `MY_AI -> SETTINGS` nested `SETTINGS` inside `MY_AI`'s saved state; bottom-bar navigation using `saveState`/`restoreState` trapped the user when trying to jump to `PROJECTS`.
   - **Fix:** Added a centralized `navigateTopLevel(route)` helper that skips no-op taps on the current route, ensures `Routes.HOME` exists at the root before navigating, pops up to `Routes.HOME` (`inclusive = false`), and uses `launchSingleTop = true` without nested `saveState`/`restoreState`. Wired bottom bar, Home quick tiles, `SETUP -> onOpenAiSetup`, and `MY_AI -> onOpenProviderSettings` through it.

---

### P1 — High (Security, Crashes, Leaks, CI, Destructive UX)

4. **Unconfirmed destructive deletion of recent AI chats** — **FIXED**
   - **File:** `MyAiScreens.kt:136, 358-381`
   - **Root Cause:** Tapping the delete icon on a Recent Chat deleted the thread and messages immediately with no confirmation.
   - **Fix:** Added `deleteThreadTarget` confirmation `AlertDialog` with explicit Delete and Cancel actions.

5. **`MyAiViewModel.openThread` null-thread race** — **FIXED**
   - **Files:** `MyAiViewModel.kt`, `AiRepository.kt`
   - **Root Cause:** Opening a thread before `threads` `StateFlow` finished emitting left `activeThread` null.
   - **Fix:** Added `AiRepository.getThread(threadId)` fallback when the thread is not yet present in `threads.value`.

6. **Invisible Unicode bidi character (`U+200E`) caused OkHttp Authorization crash** — **FIXED (Earlier in session)**
   - **Files:** `MultiProviderAiClient.kt`, `ApiKeyVault.kt`, `AiRepository.kt`, `SettingsScreen.kt`
   - **Error:** `Network error: Unexpected char 0x200e at 7 in Authorization value` (plus stale `"No API key stored yet"` label).
   - **Fix:** Added `sanitizeApiKey()` / `sanitizeToken()` (printable ASCII `0x21..0x7E`) on UI input, vault save & read, repository updates, and OkHttp request construction; made `existingMasked` reactive to `savedKeyIds`.
   - **Regression Test:** `sanitizeApiKey strips invisible bidi marks and whitespace` (passed).

7. **Zip Slip hardening & unsanitized imported archive filename** — **FIXED**
   - **Files:** `ProjectFileStore.kt:190`, `ProjectRepository.kt:549`
   - **Root Cause:** Canonical path prefix check lacked trailing `File.separator`, and imported layer `fileName` was not stripped to basename.
   - **Fix:** Enforced `outFile.canonicalPath.startsWith(destDir.canonicalPath + File.separator)` and sanitized `fileName` via `File(lObj.getString("fileName")).name`.

8. **`MediaExtractor` leak on null MIME track** — **FIXED**
   - **File:** `AudioWaveformExtractor.kt:74`
   - **Fix:** Released `MediaExtractor` before returning early when `KEY_MIME` is null.

9. **Editor & onion-skin bitmap memory leaks** — **FIXED**
   - **File:** `EditorViewModel.kt:172-173, 708-710`
   - **Fix:** Recycled replaced `onionPrevBitmap`/`onionNextBitmap` in `loadFrameAssets`, and recycled `layerBitmaps`, `onionPrevBitmap`, and `onionNextBitmap` in `onCleared()`.

10. **Cloud backup & device transfer included AndroidKeyStore-bound prefs** — **FIXED**
    - **Files:** `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
    - **Fix:** Excluded `sharedpref/flipaclip_encrypted_vault.xml` because AndroidKeyStore keys cannot be transferred/restored across devices.

11. **`Mp4Encoder.kt` `[WrongConstant]` lint error & audio track index bug** — **FIXED (Earlier in session)**
    - **File:** `Mp4Encoder.kt`
    - **Fix:** Mapped `MediaExtractor.SAMPLE_FLAG_*` explicitly to `MediaCodec.BUFFER_FLAG_*` and tracked `selectedAudioTrackIndex` instead of assuming track `0`.

12. **GitHub Actions CI failure (run `51357988920` / job `158670469160`)** — **FIXED locally, pending push**
    - **File:** `.github/workflows/build-apk.yml`
    - **Fix:** Upgraded to `actions/checkout@v5`, `actions/setup-java@v5` (JDK 21 Temurin), `android-actions/setup-android@v4`, `actions/upload-artifact@v5`; added SDK 37.0/37 + build-tools 37.0.0 install step and `debug.keystore.base64` restore step.

---

### P2 — Medium (State Consistency & Accessibility)

13. **`clearAllKeys()` left provider `verificationStatus` as `VERIFIED` in Room** — **FIXED**
    - **Files:** `FlipaclipDaos.kt` (`AiProviderDao.resetKeyRequiredStatuses`), `AiRepository.kt` (`clearAllKeys`), `MyAiViewModel.kt` (`clearAllKeys`)
    - **Fix:** Clearing stored keys now also resets affected provider statuses in Room to `UNCONFIGURED`.

14. **`ChatBubble` copy button touch target was 32dp (< 48dp accessibility minimum)** — **FIXED**
    - **File:** `MyAiScreens.kt`
    - **Fix:** Removed `.size(32.dp)` override on the `IconButton` so it retains a 48×48dp touch target.

---

### P2 / P3 — Noted / Deferred (Non-Blocking)

| Priority | File & Line | Finding | Notes |
| --- | --- | --- | --- |
| P2 | `MyAiScreens.kt:81, 396` | Deprecated `LocalClipboardManager` API | Works today; migrate to `LocalClipboard` in a future Compose cleanup |
| P2 | `AndroidManifest.xml:17` | `android:usesCleartextTraffic="true"` | Intentional so users can connect to local HTTP LLM servers (e.g., Ollama / LM Studio on LAN); consider narrowing with a `network_security_config.xml` if LAN HTTP is later restricted |
| P2 | `ProjectRepository.kt:568-573` | `.fcai` import thumbnail renders only the first visible layer | Visual fidelity limitation on multi-layer imports; compositing all visible layers would match editor thumbnails |
| P2 | `EditorViewModel.kt:502` | `shiftActiveLayer` allocates a bitmap copy per drag event | Previous copy cannot be blindly recycled if referenced in `undoStack`/`redoStack`; optimize later with gesture-start snapshot or canvas offset |
| P3 | `EditorScreen.kt:551, 558, 580, 608, 1019-1020` | Per-frame `AndroidPaint()` allocations inside Compose `Canvas` draw pass | Minor GC overhead during rapid drawing/playback; hoist with `remember` |
| P3 | `ProjectsScreen.kt` | Document picker uses `*/*` MIME fallback for `.fcai` files | Practical Android SAF compatibility tradeoff since `.fcai` has no registered OS MIME type |
| P3 | `app/build.gradle.kts` | `google-services` plugin configured with missing-JSON tolerance | Template baseline (no Firebase used); harmless build log noise |

---

## 5. Next Steps for User

1. Push the updated workspace files (including `.github/workflows/build-apk.yml`, all modified Kotlin/XML files, and this audit report) to `https://github.com/problemg48-eng/Flipaclip-AI-` to trigger the updated GitHub Actions CI workflow.
2. Verify on a physical device or emulator:
   - Connect an AI provider, start a chat, send a message, receive a reply, and leave/reopen the thread — confirm all messages persist.
   - Open **My AI** → **Settings** → **Projects** (and **Setup** → **AI Setup** → **Projects**) — confirm switching works reliably.
   - Delete a Recent Chat and confirm the dialog appears before removal.
   - Draw across multiple layers, reorder/hold frames, and confirm layers remain intact.
