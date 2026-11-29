# ApiClient Optimization Tracker (`v1.0.0`)

Last Deep Scan: `2026-11-28`

---

## Summary Status

- **Completed Optimizations:** `22` items across Compose UI, Threading, Networking, Room/SQLite, Security, and Build/APK Size
- **Remaining / Backlog Items:** `7` optional & next-milestone items for `v1.1.0+`

---

## Completed Optimizations (Done)

### 1. Compose UI & Recomposition
- [x] **`@Immutable` Domain & UI Models (`ApiModels.kt`, `AppStateViewModel.kt`)** — Annotated `KeyValueEntry`, `AuthConfig`, `ResponseAssertion`, `AssertionResult`, `RequestDraft`, `ExecutionResult`, `CollectionSummary`, `SavedRequestItem`, `HistorySummary`, `HistoryItem`, `EnvVariableModel`, `EnvironmentModel`, and `ApiWorkspaceUiState` with `@Immutable` so Compose skips unchanged subtrees.
- [x] **Precomputed Environment Lookups (`AppStateViewModel.kt`)** — Moved `activeEnvironment`, `activeVariablesMap`, and `selectedEnvForEditing` out of computed getters (which reallocated maps on every read) into the `combine(...)` pipeline.
- [x] **Windowed Large-Payload Rendering (`CodeHighlighter.kt`)** — `LineNumberedCodeViewer` initially renders up to `24 KB` (`MAX_INITIAL_PREVIEW_CHARS`) with an on-demand **Load full** toggle, avoiding Skia `Paragraph` layout freezes on large responses.
- [x] **Zero-Split Line Counting (`CodeHighlighter.kt`)** — Replaced `code.split('\n')` list allocation with `displayedCode.count { it == '\n' } + 1`.
- [x] **Memoized VisualTransformations & Placeholders (`CodeHighlighter.kt`, `RequestScreen.kt`, `RequestSubTabs.kt`)** — Shared a single compiled `Regex` in `EnvVariableVisualTransformation.Companion`, added `VariableResolver.hasPlaceholders()` fast check, and wrapped `EnvVariableVisualTransformation` and URL preview resolution in `remember(...)`.
- [x] **Stable Keys Across Lists (`HomeScreen.kt`, `RequestScreen.kt`, `RequestSubTabs.kt`, `ResponseSubTabs.kt`, `EnvironmentsScreen.kt`, `CollectionDetailScreen.kt`)** — Added explicit `LazyColumn` item keys and `key(item.id)` wrappers for parameter/header/assertion/environment rows.
- [x] **Memoized Collection Detail Filtering (`ApiClientApp.kt`)** — Wrapped collection lookup and `savedRequests.filter { ... }` in `remember(...)`.
- [x] **Modular Screen Splitting (`ResponseScreen.kt`, `ResponseSubTabs.kt`, `RequestSubTabs.kt`)** — Split large screens under the 550-line modular guideline for faster incremental compilation and cleaner recomposition scopes.

### 2. Threading & Off-Main-Thread Execution
- [x] **Off-Main Syntax Highlighting & Search (`CodeHighlighter.kt`, `ResponseSubTabs.kt`)** — Moved `highlightJsonText(...)` and response search hit counting into `produceState` + `withContext(Dispatchers.Default)` (capped at 500 inline highlight spans).
- [x] **Off-Main History Hydration & JSON Formatting (`AppStateViewModel.kt`)** — Moved `openHistoryItem`, `openSavedRequest`, `formatJsonBody`, `launchFromQuickInput`, `importCurlIntoDraft`, `addAssertion`, and `removeAssertion` JSON/cURL/assertion work to `Dispatchers.Default` / `Dispatchers.IO`.
- [x] **Background HTTP Parsing (`HttpExecutor.kt`)** — Runs JSON pretty-printing, content-type detection, and assertion evaluation inside `Dispatchers.Default`.

### 3. Networking & Memory Bounds (`HttpExecutor.kt`)
- [x] **Shared OkHttpClient & Connection Pool** — Single shared `OkHttpClient` with `ConnectionPool(5, 5, MINUTES)` and cached per-timeout client instances via `ConcurrentHashMap`.
- [x] **Bounded 512 KB Streaming Reader** — Reads response streams in 8 KB chunks capped at `MAX_PREVIEW_BYTES = 512 KB` and checks `!source.exhausted()` without allocating extra `Buffer` objects.
- [x] **Binary Payload Guard** — Detects `image/*`, `audio/*`, `video/*`, `font/*`, `application/pdf`, `application/zip`, `application/gzip`, and `application/octet-stream` before UTF-8 decoding to prevent garbled strings and RAM spikes.
- [x] **JSON Pretty-Print Guard (`JsonSyntaxUtils.kt`)** — Skips `JSONTokener` re-indentation above `120,000` chars to avoid 3x memory expansion.
- [x] **In-Flight Request Cancellation (`HttpExecutor.kt`, `AppStateViewModel.kt`)** — Uses `suspendCancellableCoroutine` with `Call.cancel()` and UI cancel control.

### 4. Database & Storage (`ApiDatabase.kt`, `ApiDao.kt`, `ApiEntities.kt`, `ApiWorkspaceRepository.kt`)
- [x] **SQLite Indices + Non-Destructive `MIGRATION_1_2`** — Added indices on `saved_requests(collectionId)`, `saved_requests(updatedAt)`, `env_variables(environmentId)`, and `request_history(executedAt)`.
- [x] **Lightweight History Projection** — `observeRecentHistorySummaries()` fetches only metadata (`HistorySummaryRow`, `LIMIT 20`) instead of 32 KB response bodies on startup; full `HistoryItem` is loaded via `getHistoryById(id)` only when opened.
- [x] **History Retention Pruning & Body Caps** — Caps stored history request bodies at `16 KB`, response bodies at `32 KB`, and prunes history beyond `50` entries.

### 5. Security, Build & APK Size (`app/build.gradle.kts`, `AndroidManifest.xml`, `proguard-rules.pro`)
- [x] **R8 Minification, Resource Shrinking & PNG Crunching** — Enabled `isMinifyEnabled = true`, `isShrinkResources = true`, and `isCrunchPngs = true` on `release`, plus Room/OkHttp rules in `proguard-rules.pro`.
- [x] **Unused Dependency Pruning & Packaging Excludes** — Commented out unused Firebase/Retrofit/Moshi/CameraX/Location libraries and stripped `META-INF/*` license notices and `DebugProbesKt.bin`.
- [x] **Backup Hardening** — Set `android:allowBackup="false"` in `AndroidManifest.xml` so locally persisted bearer tokens and secrets are not backed up unencrypted.

---

## Remaining / Future Optimizations (Backlog for `v1.1.0+`)

### Priority 1 — High ROI
- [ ] **Replace `material-icons-extended` with Targeted Vector Drawables (`app/build.gradle.kts`, `res/drawable/`)**
  - Currently `material-icons-extended` (~30 MB dependency) slows down **debug** APK builds and dexing (R8 already strips unused icons in release). Importing only the ~19 used Material Symbol XML vectors into `res/drawable/` will noticeably speed up debug builds and reduce debug APK size.
- [ ] **Baseline Profile Generation (`androidx.profileinstaller`)**
  - Add a Baseline Profile to pre-compile hot Compose startup, `HomeScreen`, and `LineNumberedCodeViewer` code paths ahead-of-time (AOT), reducing cold-start latency and first-scroll frame drops.
- [ ] **Local Secret Encryption (`EnvVariableEntity`, `SavedRequestEntity`)**
  - Encrypt `isSecret = true` environment variable values and `authJson` credentials at rest using Android Keystore (`AES/GCM/NoPadding`) instead of plain SQLite text.

### Priority 2 — Medium ROI (UX & Scale)
- [ ] **Line-Virtualized Code Viewer (`LazyColumn` Chunking)**
  - Replace the single `Text` block inside `LineNumberedCodeViewer` when **"Load full"** is tapped on 200 KB–512 KB responses with chunked 50-line `LazyColumn` segments so even full 512 KB payloads scroll at 60/120 fps.
- [ ] **Granular `StateFlow` Slices per Screen (`AppStateViewModel.kt`)**
  - Split `quickInput`, `requestDraft`, and `executionResult` into dedicated flows or `State` holders so typing a character in `RequestScreen` does not re-emit `ApiWorkspaceUiState` to top-level navigation.
- [ ] **Stream Large Responses / Exports to File (`ResponseScreen.kt`, `HttpExecutor.kt`)**
  - Support saving responses >512 KB directly to cache/Downloads via Storage Access Framework (`CreateDocument`) instead of keeping large share strings in memory.

### Priority 3 — Networking Features
- [ ] **Multipart Form-Data & Binary Body Upload (`RequestSubTabs.kt`, `HttpExecutor.kt`)**
  - Add `MultipartBody` support using the zero-permission Photo Picker / document picker (`OpenDocument`) for API endpoints requiring file uploads.
