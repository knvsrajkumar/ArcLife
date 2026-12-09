# ARC LIFE – Developer Guide

Covers ARC LIFE 1.1.0 (versionCode 11, database version 5).

---

## 1. What the app is (and is not)

ARC LIFE is an Android app backed by **Firebase** (phone Auth, Firestore sync, Cloud Functions for ARC AI). Data is kept in a Room/SQLite database
(`arclife.db`, the offline source of truth) and DataStore files inside the app's private storage, and synced to Firestore.
Network use: Firebase Auth/Firestore/Functions, Open Food Facts barcode lookups and the opt-in update check (section 11).

## 2. Tools

- **Building through GitHub (recommended):** no installs needed, just a GitHub account.
- **Building locally (optional):** JDK 17, Android Studio (Koala or newer) and Git.
  - `./gradlew` isn't committed. In Android Studio use *Gradle → Tasks*, or run `gradle` 8.7+.

Versions: AGP 8.5.2, Kotlin 1.9.24, KSP 1.9.24-1.0.20, Compose BOM 2024.06.00 (Material 3 1.2.1),
compileSdk/targetSdk 34, **minSdk 26**.

Libraries (no others): core-ktx, activity-compose, lifecycle (runtime/compose/viewmodel), navigation-compose,
Compose UI + Material 3 (core icons only), Room (runtime, ktx, KSP compiler), DataStore Preferences,
WorkManager, JUnit 4 for tests. Biometrics use the platform `android.hardware.biometrics` API, JSON uses the
platform `org.json`, and HTTP uses `HttpURLConnection`.

## 3. Architecture

One direction of dependency: **ui → data → domain**. `domain/` depends on nothing Android.

| Layer | Folder | Job |
|---|---|---|
| UI | `ui/` | Compose screens + ViewModels (state as `StateFlow`). No SQL here. |
| Data | `data/` | Room DB, DAOs, repositories, DataStore, alarms, backup, update checker. |
| Domain | `domain/` | Pure Kotlin rules: health maths, safety limits, planners, cycle estimates, analytics, theme colour maths, assistant, backup/CSV rules, PIN rules, update rules. Fully unit-tested. |

`ArcLifeApp` creates `AppContainer`, which provides manual dependency injection with lazy singletons.
ViewModels are built by `AppViewModelProvider.Factory` (`ui/ViewModels.kt`), and each screen gets one with
`viewModel(factory = AppViewModelProvider.Factory)`.

`MainActivity` owns two activity-scoped ViewModels:
- `MainViewModel`: profile, weights, settings (theme) and the automatic update check.
- `LockViewModel`: app-lock state; `onStart`/`onStop` drive re-locking.

`ArcApp` draws the theme, the NavHost (routes in `Routes`), the lock overlay and the update popup.

## 4. Folder structure

```
app/build.gradle.kts            versions, signing, BuildConfig.UPDATE_REPO
app/src/main/java/com/arclife/app/
  ArcLifeApp.kt  ArcActivity.kt
  data/AppContainer.kt
  data/db/        entities (Profile, Weight, Tracking*, Planner*, Cycle*), DAOs, ArcDatabase, Migrations.kt
  data/repo/      ProfileRepository, TrackingRepository, PlannerRepository, CycleRepository
  data/prefs/     SettingsRepository (DataStore "settings"), SecurityRepository (DataStore "security"), Biometrics
  data/alarm/     ReminderScheduler, ReminderReceiver + RescheduleReceiver, Notifier
  data/backup/    BackupManager (JSON/CSV), AutoBackup (+ AutoBackupWorker)
  data/update/    UpdateChecker
  domain/         HealthCalculator, Models, Tracking, Nutrition, Planner, CycleCalculator, Analytics,
                  ThemeRules, AssistantEngine, BackupRules, SecurityRules, UpdateRules,
                  ProfileRules (OnboardingRules, BodyRules, WomensHealthRules, UninstallRules)
  ui/             ArcApp, ViewModels, theme/, common/ (components, charts, pickers, formatters),
                  home/ body/ diet/ workout/ water/ sleep/ tracking/ planner/ women/ analytics/
                  assistant/ settings/ backup/ security/ update/ profile/
app/src/test/   domain tests + data/MigrationSchemaTest
app/schemas/    exported Room schemas (commit these)
.github/workflows/build.yml     CI: tests, debug APK, signed APK (if secrets), Room schemas
.github/workflows/release.yml   signed GitHub Release + update.json on a v* tag
docs/release-notes/             optional notes per tag (e.g. v1.0.0.md)
```

## 5. Database (version 8)

All tables except `profile` use a **UUID text primary key**, so backups can merge without duplicates.
Dates are `epochDay` (days since 1970-01-01, local date), and times are minutes from midnight.

| Version | Tables added |
|---|---|
| 1 | `profile` (single row id = 1), `weight_entries` |
| 2 | `food_entries`, `workout_entries`, `water_entries`, `sleep_entries` (each indexed on `epochDay`) |
| 3 | `timetable_blocks` (index `dayOfWeek`), `calendar_events` (index `epochDay`), `reminders`, `checklist_items`, `checklist_checks` (PK `itemId`+`epochDay`, index `epochDay`) |
| 4 | `period_entries` (index `startDay`), `cycle_day_logs` (PK `epochDay`); both are private women's-health data |
| 5 | `profile` rebuilt: `heightCm` and `currentWeightKg` are now **nullable** (minimal onboarding). `MIGRATION_4_5` creates `profile_new`, copies every column, drops `profile` and renames `profile_new` to `profile`. |

Enum-like columns store enum **names** (e.g. `MealType.BREAKFAST`). Unknown names fall back safely (`from()`).

### Changing the schema safely (protects user data)

1. Edit or add the entity and add it to `@Database(entities = …)`.
2. Increase `version` in `ArcDatabase`.
3. Write `MIGRATION_N_N+1` in `data/db/Migrations.kt` with SQL that matches the entity **exactly**:
   - Int, Long and Boolean map to `INTEGER`; Float and Double to `REAL`; String to `TEXT`.
   - A non-null field gets `NOT NULL`.
   - Indices are named `index_<table>_<column>`.
   - New NOT NULL columns on existing tables need `ALTER TABLE … ADD COLUMN … NOT NULL DEFAULT …`.
4. Add it to `ALL_MIGRATIONS`.
5. To change a column's type or nullability, rebuild the table like `MIGRATION_4_5`: CREATE `x_new` → `INSERT INTO x_new (cols) SELECT cols FROM x` → DROP `x` → `ALTER TABLE x_new RENAME TO x`. `MigrationSchemaTest` understands this pattern: it checks the copy lists every column in the same order on both sides, and that the final table matches Room's schema.
6. Push. CI runs `MigrationSchemaTest`, which executes every migration against a recording fake database and
   compares it with the schema Room generated from your entities. A mismatch fails the build **before** any APK is made.
7. Download the `room-schemas` artifact from the run and commit `app/schemas/...` (see 5.1).

**Never** add `fallbackToDestructiveMigration()`. It silently deletes everyone's data.

### 5.1 Committing the Room schema files

Room writes `app/schemas/com.arclife.app.data.db.ArcDatabase/<version>.json` during the build. These files
couldn't be generated on the development PC (no Android SDK), so they come from CI:
open the green run → **Artifacts → room-schemas** → unzip into `app/schemas/` → commit.

**Still to do:** `app/schemas/` is not in the repository yet. After the first green CI run of 1.2.0, commit the
artifact (it should contain every version up to `7.json`):
`git add app/schemas && git commit -m "Add Room schemas" && git push origin main`.

Keep every version's file. It is the permanent record of what each database version looked like.

## 6. Settings and security storage

- `settings` DataStore (`SettingsRepository`) holds the women's health switches, theme, auto-backup folder
  and options, and update checks.
  - **Defaults are the privacy-safe choice:** cycle tracking off, auto-backup off, update checks off.
  - It also records the last verified full export (`lastFullExportAt`, `lastFullExportUri`) for the uninstall gate.
- `security` DataStore (`SecurityRepository`) holds the PIN hash, salt, iterations, biometric switch,
  timeout, secure-window flag and failed-attempt counter.
  - The PIN itself is never stored. `SecurityRules.hash` uses PBKDF2WithHmacSHA256, 100,000 iterations and a 16-byte random salt.
- Neither file is in backups, and `android:allowBackup="false"` keeps everything out of Google cloud backup.

## 6a. Onboarding, Women's Health gating and the uninstall gate

- **First launch** (`ui/profile/SetupScreen.kt`, `SetupViewModel`) asks only for a name and a `Gender`.
  `ProfileRepository.createMinimalProfile` saves a profile with `heightCm`/`currentWeightKg` = null and safe defaults.
  Everything else is edited later in `ProfileScreen` (`ProfileFormViewModel`).
- **Missing height or weight:** `HealthCalculator.Inputs` takes nullable values. `guidance()` then returns
  `missingBodyData = true`, no BMI or calorie targets, and the default 2000 ml water target (or a weight-based one
  if only weight is known). Home shows the "Add your height and weight…" card (`ProfileEntity.hasBodyData()`).
- **Women's Health** is visible only when `WomensHealthRules.isVisible(gender, switch)` is true, i.e. Female + switch on.
  Use the helpers `womensHealthVisible(profile, settings)` and `womensHealthAvailable(profile)` in `ui/common/ProfileGuidance.kt`
  for every menu, card, backup option or command. `AutoBackupWorker` and `BackupViewModel` also refuse to include cycle
  data for non-Female profiles. On a gender change away from Female, `ProfileFormViewModel` asks (keep hidden / delete)
  when `WomensHealthRules.mustAskAboutCycleData` is true. Cycle data is never deleted silently.
- **Uninstall gate** (`ui/profile/DataSafety.kt`): `DataSafetyViewModel` writes a full backup (`BackupManager.writeFullBackup`,
  including cycle data), reads it back (`exportedFileSize`) and records it. The dialog's Uninstall button is enabled only while
  `UninstallRules.canUninstall(...)` is true (verified, non-empty, at most 5 minutes old). It then calls `launchSystemUninstall`
  (`Intent.ACTION_DELETE`). Android offers no way to intercept uninstalls started from system Settings or the launcher.

## 7. Permissions

| Permission | Used by |
|---|---|
| `POST_NOTIFICATIONS` | Reminder/event notifications (requested at runtime on Android 13+). |
| `SCHEDULE_EXACT_ALARM` | Exact reminder times. If not granted, `setAndAllowWhileIdle` is used instead. |
| `RECEIVE_BOOT_COMPLETED` | `RescheduleReceiver` re-arms alarms after reboot. It also listens for app update, time change, time-zone change and exact-alarm permission change. |
| `VIBRATE` | Notifications. |
| `USE_BIOMETRIC` | Fingerprint/face unlock (Android 10+). |
| `INTERNET` | Opt-in update check only. |
| `REQUEST_DELETE_PACKAGES` | Lets *Profile → Uninstall ARC LIFE* start Android's own uninstall screen (`Intent.ACTION_DELETE`) after a verified export. Falls back to the app's system settings page. |

## 8. Alarms and notifications

- `ReminderScheduler` keeps **one alarm per reminder or event**: the next occurrence, computed by `ReminderRules.nextTrigger`.
  Each PendingIntent is made unique with a data URI (`arclife://reminder/<id>`, `arclife://event/<id>`).
- `ReminderReceiver` shows the notification, then schedules the following occurrence from now + 1 minute.
  - One-time reminders disable themselves after firing.
  - Water reminders are skipped once today's target is met.
- Alarms are re-armed on every app start, after restore, and by `RescheduleReceiver`.
- Notification channel: `reminders` (high importance). Small icon: `res/drawable/ic_stat_arc.xml`.

## 9. Theme engine

`ArcLifeTheme(settings)` builds the colour scheme from an `AccentColor` seed with `ColorMath`, which raises
contrast to at least 4.5:1. It supports dynamic colour (Android 12+), an AMOLED black override and a
typography scaled by `TextScale`.

## 10. Backup and restore

- **Format:** `{ format: "arclife-backup", formatVersion: 1, dbVersion, appVersionCode, createdAt, includesCycleData, tables: { <table>: [ … ] } }`.
- Each table has a `Codec` in `BackupManager` (to/from JSON, key, insert, range checks).
  **When you add a table, add a codec.**
- **Restore:**
  - `MERGE` inserts only keys not already present.
  - `REPLACE` writes a safety copy to `filesDir/pre-restore-backup.json` first (the "Undo last restore" button), then deletes and re-inserts the tables in the file.
  - Both run in one transaction. Tables absent from the file are left untouched.
- Files with a newer `formatVersion` or `dbVersion` are refused.
- **Auto backup:** `AutoBackup.schedule` sets up periodic WorkManager work. `AutoBackupWorker` writes
  `arclife-auto-YYYY-MM-DD.json` into the user's SAF tree URI (persisted permission) and keeps the newest 5.
- **CSV:** `CsvRules` builds a daily summary with RFC 4180 quoting and spreadsheet-formula neutralising.

## 11. GitHub updates and releases

### 11.1 How the app checks

- `BuildConfig.UPDATE_REPO` (`owner/name`) is set at build time from `ARC_UPDATE_REPO`, or else from `GITHUB_REPOSITORY`, which Actions sets automatically. Local builds leave it empty, which disables update checks.
- `UpdateChecker` downloads `https://github.com/<repo>/releases/latest/download/update.json`:
  HTTPS only, 10-second timeouts, 64 KB limit, generic User-Agent, no personal data.
- `UpdateRules.decide` makes the decision:
  - newer `versionCode` means an update is available;
  - `minSupportedVersionCode` above the installed version makes it required;
  - "skipped" hides that version from automatic checks only;
  - the APK URL **must** be `https://github.com/<repo>/releases/download/<tag>/<file>.apk`.
- Automatic checks run at most once a day, and only if the user turned them on.
  The *Check now* button counts as consent for one request.

`update.json`:

```json
{
  "versionCode": 10,
  "versionName": "1.0.0",
  "apkUrl": "https://github.com/OWNER/REPO/releases/download/v1.0.0/ARC_LIFE_v1.0.0.apk",
  "sha256": "<64 hex>",
  "notes": "What's new…",
  "minSupportedVersionCode": 1
}
```

**The repository's releases must be public.** Assets of a private repo return 404 to the app. If the code repo
stays private, create a public repo just for releases and set the Actions **variable** `ARC_UPDATE_REPO`
(Settings → Secrets and variables → Actions → Variables) to `owner/public-repo`. Then publish the release there.
`release.yml` builds the URLs from that variable, but `gh release create` publishes to the current repo, so in
that setup copy the two assets to the public repo by hand.

### 11.2 Making a signed release (`release.yml`)

1. Raise `versionCode` (always +1) and set `versionName` in `app/build.gradle.kts`.
2. Optional: write `docs/release-notes/vX.Y.Z.md`.
3. Commit and push, then tag and push the tag:
   ```
   git tag v1.0.0
   git push origin v1.0.0
   ```
   You can also run *Release ARC LIFE (signed)* from the Actions tab and enter the tag.
4. The workflow:
   1. stops if the signing secrets are missing or the tag ≠ `v` + versionName;
   2. runs the unit tests;
   3. builds and **verifies** the signed APK;
   4. writes `update.json` (with SHA-256);
   5. creates the GitHub Release with `ARC_LIFE_vX.Y.Z.apk` and `update.json`.
5. Installed apps with update checks on will see the popup within a day.

`build.yml` runs on every push and PR:
1. unit tests (including the migration check);
2. debug APK;
3. the Room schemas artifact;
4. a signed release APK artifact, if the secrets exist.

It no longer publishes releases.

### 11.3 Signing (the one rule that protects users' data)

Android only installs an update over an app signed with the **same key**. Create one key, keep it forever,
and store it in four repository secrets: `ARC_KEYSTORE_BASE64`, `ARC_KEYSTORE_PASSWORD`, `ARC_KEY_ALIAS`, `ARC_KEY_PASSWORD`.
The exact commands are in `README.md`. Keep the `.jks` file and its passwords outside GitHub.
Debug APKs use a throwaway key and can't update a release install.

## 12. Testing

- **Unit tests** (`app/src/test`), run by CI before every build:
  - `HealthCalculatorTest`: safety maths.
  - `TrackingRulesTest`: workouts, sleep, water, nutrition, food catalogue.
  - `PlannerRulesTest`: day masks, timetable, calendar grid, reminders, streaks.
  - `CycleAndAnalyticsTest`: cycle estimates, analytics.
  - `ThemeAndAssistantTest`: colour contrast, assistant topics and safety replies.
  - `BackupRulesTest`: header validation, merge plan, file names, CSV.
  - `SecurityRulesTest`: PIN rules, hashing, lockout, re-lock.
  - `UpdateRulesTest`: repo/URL trust, check interval, decisions.
  - `ProfileRulesTest`: onboarding, optional height/weight, Women's Health gating, uninstall gate, health maths without body data.
  - `MigrationSchemaTest`: migrations vs Room's generated schema.
- **Rule:** every new rule in `domain/` gets a unit test.
- Run locally: `gradle testDebugUnitTest`, or push and read the Actions result.
- There are no instrumented (on-device) tests. Use the phone test checklist in the release notes / README.

## 13. Performance notes

- Lists are bounded by date-range queries on indexed `epochDay` columns. Sleep shows 30 nights and weight history 10 entries.
- ViewModels use `stateIn(WhileSubscribed(5000))`, so database observers stop shortly after a screen closes.
- PIN hashing and backup work run on `Dispatchers.Default`/`IO`.
- Charts are plain Compose `Canvas` drawing; no chart library.
- R8/minification is **off** for release (`isMinifyEnabled = false`). Turning it on is a future step that needs on-device testing (Room, WorkManager workers and enum names must survive shrinking).

## 14. Safety and privacy rules (must be kept in every change)

- No calorie or weight-loss targets for under-18s, or during pregnancy/breastfeeding (`HealthCalculator.guidance`).
- No extreme targets: at least 1200 kcal; loss ≤ 0.5 kg/week (≤ 1% of body weight); gain 0.25 kg/week; no loss plan if BMI or target BMI < 18.5.
- Nutrition, burn and cycle figures are always labelled as estimates.
- Menstrual tracking is off by default, hidden from Home by default, and excluded from backups/CSV unless chosen.
- Nothing is sent anywhere without consent. The update check is the only network use and is opt-in.
- The assistant refuses crash diets and points crisis/urgent wording to emergency help.

## 15. Git and GitHub day to day

### First-time setup
```
git init
git add .
git commit -m "ARC LIFE"
git branch -M main
git remote add origin https://github.com/<you>/<repo>.git
git push -u origin main
```
Use a Personal Access Token (or GitHub Desktop / `gh auth login`) when Git asks for a password.

### Every change
```
git status
git add -A
git commit -m "Describe the change"
git push
```
Then open **Actions**, wait for the green tick, and download the APK from **Artifacts**.

### Other useful commands
```
git pull                      # get changes from GitHub
git log --oneline             # history
git diff                      # uncommitted changes
git restore <file>            # discard your edits to one file
git revert <commit-id>        # safely undo an old commit
git checkout -b feature/x     # work on a branch (PR builds run too)
```

## 16. Troubleshooting

| Problem | Fix |
|---|---|
| Actions run is red | Open the run → red step → copy the error and send it. Unit test reports are uploaded as `test-reports`. |
| `MigrationSchemaTest` fails | Your migration SQL doesn't match the entity. The message names the table and shows expected vs actual columns. |
| Release workflow: "Tag does not match versionName" | Tag must be `v` + `versionName`, e.g. `v1.0.0`. |
| Release workflow: "Signing secrets are missing" | Add the four secrets (README). |
| In-app "No published release with update information" | Releases are private, or no release has an `update.json` yet. |
| "App not installed" on phone | Different signing key (debug vs release) or lower versionCode. |
| Secrets not working | Names are case-sensitive; the base64 must be one line (`base64 -w0`). |

## 17. Adding a feature (checklist)

1. Entity + DAO + migration + codec in `BackupManager` (if it stores data).
2. Repository method.
3. Rule in `domain/` + unit test.
4. ViewModel + initializer in `ui/ViewModels.kt`.
5. Screen + route in `ArcApp.kt` + a way to reach it.
6. Raise `versionCode`/`versionName`.
7. Update the three guides in `docs/`.
8. Push and read the build result.

## 18. Version 1.2: design system, branding and chat

- Design engine: domain/DesignSystem.kt (ThemeSpec, TextSpec, palette and contrast rules),
  domain/ThemePacks.kt (packs and the ThemeCodec text format). Compose side: ui/theme/Theme.kt
  (ArcTokens, Arc.tokens / Arc.colors, ArcTheme) and ui/theme/Fonts.kt. Screens use tokens and
  MaterialTheme.typography, never hard-coded colours.
- Design kit ui/design/: GlassCard, ArcButton, ArcChip, arcClickable (ripple, scale, glow,
  haptic, hover, focus), ArcBackdrop (gradient, motifs, star field), emblems, ProgressRing,
  Canvas charts, Skeleton, EmptyState, PillNavBar, ArcSplash, ArcIcons.
- Storage: active theme, text and branding in DataStore "appearance" (AppearanceRepository);
  saved themes in Room saved_themes (v6); chat history in chat_messages (v7). Both migrations
  are in Migrations.kt and checked by MigrationSchemaTest. Appearance and saved themes are in
  backups; the AI key is not.
- Branding: BrandingManager (logo crop/save, launcher aliases, pinned shortcut). The real
  activity is ArcActivity; launcher entries are activity-aliases, and the default alias keeps
  the old .MainActivity name so existing home-screen icons survive the update.
- Chat: domain/ChatParsing.kt, ChatIntents.kt, TimetableGenerator.kt, ThemeGenerator.kt,
  ChatActionCodec.kt; UI in ui/assistant/. Optional online AI in data/ai/: AiKeyStore (Android
  Keystore AES-GCM) and HttpAiProvider (OpenAI-compatible or Anthropic Messages API).
- Fonts: res/font/*.ttf (SIL OFL 1.1); licences in licenses/fonts/.

## Food scan (1.3.0)
- `ui/diet/FoodScanScreen.kt` + `FoodScanViewModel.kt`: CameraX (`PreviewView`, `ImageCapture`),
  `PickVisualMedia`, state machine `ScanUi` (Camera / Analysing / Meal / Label / Problem).
- `data/food/FoodScanner.kt`: Groq vision for meals, ML Kit barcode + text recognition,
  Open Food Facts lookup (OkHttp). `data/ai/GroqClient.kt`: OkHttp, key from `AiKeyStore`
  (`groq_key.bin`), errors mapped to `ScanFailure`. `data/media/ImageTools.kt`: decode with
  `inSampleSize`, EXIF rotation, downscale, JPEG, base64.
- Pure, unit-tested rules in `domain/FoodScan.kt` (`ImageSizing`, `FoodScanParser`,
  `PortionScaler`, `NutritionLabelParser`, `ScanFailure`) and `domain/MiniJson.kt`
  (org.json is stubbed in JVM tests).
- Never log images or keys. No `ACTION_VIEW`, WebView or Custom Tabs anywhere in scanning.

## Themes (1.3.0)
- `ThemeSpec` gained `gradient`, `cornerStyle`, `particles`/`particleStyle`, `headingFont`/
  `bodyFont` (pairing), `mood`, `emblemImage`/`backgroundImage` (file names), `imageFit`,
  `imageAlign`, `backgroundOpacity`, `emblemOpacity`. `ThemeCodec` writes them as new keys;
  older files still load. Exported files may add `emblemImageData=`/`backgroundImageData=`
  base64 lines (`ThemeCodec.splitImages`). Theme files and backups carry the images.
- `TextSpec` fonts are now `FontCatalog` string ids (old enum names are mapped).
- `data/media/ThemeImageStore.kt` stores images in `files/theme_images`. `LocalThemeImages`
  provides the decoded active images; `ArcBackdrop` and `ThemeEmblem` draw them.
- `domain/ThemePrompt.kt` validates the Groq JSON; `DesignRules.fixContrast` repairs palettes.
- Particles: `ParticleLayer` in `Backdrop.kt` updates its clock at most every 33 ms.
- No Room change: saved themes keep using the `spec` text column.

## Fonts (1.3.0)
- `domain/FontCatalog.kt` (ids, categories, search, fallback) and generated
  `domain/BundledFonts.kt`. `ui/theme/Fonts.kt` builds Compose families from assets
  (`Font(path, assets)`), res/font or `files/fonts` (My fonts), falling back to system sans
  when a file is missing. `assets` fonts are stored compressed and loaded with `Typeface.createFromAsset`. Release builds use R8 + resource shrinking (rules in `app/proguard-rules.pro`) and ship arm64-v8a + armeabi-v7a only.
- Adding a font: put `<Base>-Regular.ttf` (+ `-Bold.ttf`) and `OFL.txt` from google/fonts
  `ofl/<dir>/` into `assets/fonts/<id>/`, copy the OFL to `licenses/fonts/`, add a `FontDef`.
  `FontCatalogTest` fails if a listed file or licence is missing. Keep the total under 20 MB.
- Not bundled (no static Regular TTF in google/fonts): Libre Baskerville, Mountains of
  Christmas, Syncopate, Nova Square. Over the size budget: Pacifico, Lobster, Patrick Hand,
  Space Mono, IBM Plex Mono, Fira Mono, VT323.

## Branding (1.3.0)
- Name: `AppearanceRepository` (DataStore) -> `LocalBranding` at the root; logo:
  `BrandingManager` (`files/branding/logo.png`) -> `LocalBrandLogo`. Notifications get the
  logo via `Notifier.show(largeIcon = …)`. `BrandingSurfacesTest` checks every surface.
- No Room schema change in 1.3.0 (database stays at version 7); new settings live in
  DataStore and files. versionCode 13, versionName 1.3.0.
- Instrumented (device) tests are not set up because no extra test libraries are allowed;
  the branding test is a JVM test of the persistence rules and of every surface's source.

## 1.6 notes

### Web theme search
- `domain/ThemeLookup.kt`: prompt, JSON validation (`parse`), pattern → `Motif` mapping, offline fallback. Pure Kotlin and unit-tested (`ThemeLookupTest`).
- `data/ai/ThemeLookupService.kt`: Room cache (`theme_lookups`, DB v8, `MIGRATION_7_8`), then `GET /models`. If `openai/gpt-oss-120b`/`20b` is available it sends a request with `tools: [{"type":"browser_search"}]`; otherwise it uses the text model with `response_format: json_object` ("Based on AI knowledge"). `groq/compound*` is not used: Groq decommissioned those models on 2026-09-21.
- Errors map to clear messages (no key, offline, 401, 429, timeout) and always fall back to `ThemeLookup.offline`.

### Fonts and text styles
- `BundledFonts` lists every folder in `assets/fonts` (`FontRegistryTest` fails if one is missing); `res/font` holds the built-in Rajdhani, Audiowide and Atkinson.
- All text uses the tokens from `arcTypography`. Only the font picker's previews and code blocks in chat (monospace) set a family directly.
- `domain/TextPresets.kt`: 8 presets. The App coach intent `ChatIntent.TextStyleChange` shows an Apply card (codec key `textstyle`).

### Branding
- `app/build.gradle.kts` reads `branding/app_name.txt` into `resValue("string", "app_name", …)`; `app_name` was removed from `strings.xml`.
- `branding/apply-branding.sh` runs in both workflows before Gradle. If `icon.png` differs from `.default-icon.sha256`, ImageMagick writes `mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher(.png|_round.png|_fg_custom.png)` and rewrites the adaptive XML (25% padding, background from `icon_background.txt`). Only the CI workspace changes.
- In-app shortcut: `IconCompat.createWithAdaptiveBitmap`, 432 px canvas, logo 60 dp of 108 dp (`ShortcutIconRules`).

### Performance
- `LocalArcTokens` is a tracked `compositionLocalOf`. Brushes are built once per `ArcTokens`, which is `remember`ed per theme, text and mode.
- Particles: 30 FPS clock inside `repeatOnLifecycle(RESUMED)`.
- Font picker: `Debouncer` (200 ms) plus `Dispatchers.Default` filtering; LazyColumn keyed by font id.
- Chat: requests on `Dispatchers.IO`, streamed text in a single keyed item, 20-message context, requests cancelled with the `ViewModel` when you leave.
- Startup only creates notification channels and re-arms alarms in the background. Fonts, the theme cache and the Groq model list load on first use.

## 1.7 notes
- Launcher presets removed: one `.MainActivity` alias. `BrandingManager.ensureDefaultLauncher()` runs at start, so users who had another alias enabled keep an icon.
- `archivesName` comes from `branding/app_name.txt` (`arc life` → `arc-life-debug.apk`); the workflows read the same name into `APP_SLUG` for artifact and release file names.
- Sounds: `domain/SoundRules.kt` (choices, channel ids) and `data/alarm/SoundSettings.kt`. Each sound/vibration combination has its own channel (`reminders_<hash>`), and the old channel is deleted. Tones in `res/raw/arc_*.wav` are original, generated 16 kHz mono WAVs.
- `domain/ImagePalette.kt`: bucketed palette extraction (pure, tested). `ThemeLookup.imagePrompt` sends the picture to the Groq vision model.
- `domain/FontWeb.kt` + `UserFontStore.download`: https links, GitHub blob → raw, or a family name looked up in google/fonts (ofl/apache/ufl) through the GitHub contents API. 15 MB cap, then the TTF/OTF magic bytes are checked and the file must load.

## 2.0.0 architecture notes

- `data/cloud/AuthRepository` (phone OTP), `domain/OtpMachine` (pure state machine), `domain/PhoneRules`.
- `data/cloud/CloudSync` reuses `BackupManager` codecs (`cloudTables`, `cloudRecords`, `cloudApply`); `domain/SyncPlanner` does the 3-way merge. Base hashes live in `files/sync_base_<uid>.json`; the first sync never deletes.
- `firestore.rules`: owner-only; `plan`/`planExpiry` and `users/{uid}/usage` are server-only.
- `data/ai/ServerAi` calls the functions; `GroqClient` routes to the server unless a developer test key exists. `domain/AiModels` mirrors `functions/src/models.ts`.
- ARC tools: `domain/ArcTools` maps tool calls to `ChatIntent` cards; `AssistantViewModel` binds a card to its tool call and sends the result back (`arcFollowUp`, free of quota).
- Premium: `domain/Plans.kt` (prices, limits, `Entitlement`), `data/billing/Payments.kt` (`PaymentProvider`, `RazorpayProvider` stub, `DemoPaymentProvider`, `PremiumRepository`).
- Themes: `domain/CharacterPacks.kt` (restyles + new + premium packs, `isLocked`).
- Food: `domain/FoodMatcher.kt`; preprocessing in `FoodScanner.prepareMealPhoto`.
- Widget: `widget/TodayWidget` (RemoteViews), `widget/MorningBriefing` (WorkManager).
- No Room schema change in 2.0.0 (DB stays at version 8), so no migration was needed.
- Firebase and signing setup: README > "Firebase setup and server AI deploy"; one-time keystore: Actions > "Make release keystore (one time)" (`make-keystore.yml`).

## 2.1.0 notes: sign-in options, CI secrets, optional deploy

**Sign-in** (`ui/auth/LoginScreen.kt`, shown after the splash until signed in):
- *Continue with Google*: `data/cloud/GoogleSignIn` uses Credential Manager (`androidx.credentials`,
  `credentials-play-services-auth`, `googleid`) with `GetGoogleIdOption` and `default_web_client_id`, then
  `AuthRepository.signIn(GoogleAuthProvider credential)`. The string is generated by the google-services
  plugin only when Google sign-in is enabled in Firebase, so it is looked up by name (the build never breaks;
  the app says "Google sign-in isn't set up yet") and kept from resource shrinking by `res/raw/keep.xml`.
- *Continue with Email*: sign in, create account, `sendPasswordResetEmail`. Validation in `domain/EmailRules`,
  error text in `domain/AuthErrors`.
- *Continue with Mobile number*: the existing Phone Auth flow (`domain/OtpMachine`): +91 default, SMS auto-read,
  60-second resend timer, max 3 resends. Billing, quota and "operation not allowed" errors show
  `OtpMachine.PHONE_UNAVAILABLE` ("Mobile OTP isn't available right now. Please use Google or Email.").
- Remote Config `phone_login_enabled` (default `true`, `data/cloud/RemoteFlags`, parsed by `domain/LoginFlags`)
  hides the mobile option when `false`.
- *Restore from backup* (file import) is on the login screen too (`BackupViewModel`).
- **Test phone number:** Firebase → Authentication → Sign-in method → Phone → *Phone numbers for testing*,
  e.g. `+91 99999 00001` / `123456`. No SMS is sent and no billing is needed.

**Account** (`ui/settings/AccountSection.kt`): link Google / Email / Phone to the same user with
`linkWithCredential` ("account exists with a different method" maps to `AuthErrors.DIFFERENT_METHOD`), sign out,
and delete account: confirm → re-authenticate (password, Google or SMS code) → `CloudSync.deleteCloudData()`
(all subcollections and `users/{uid}`) → `FirebaseUser.delete()`. `firestore.rules` now allows the owner to
delete `users/{uid}`; paste the updated rules in the Firebase console (Firestore → Rules → Publish).

**AI before the server exists:** `domain/CloudAiFallback.isNotDeployed` treats `NOT_FOUND`, `UNAVAILABLE` and
`INTERNAL` without details as "not deployed"; `ServerAi` throws `AiServerMissingException`. ARC Coach then answers
quietly from the offline engine; food photo and theme prompt show "Cloud AI isn't set up yet. Try again later."
The hidden Developer AI settings (7 taps on the version in About) still accept a personal Groq key.

**CI secrets (5):** `GOOGLE_SERVICES_JSON` (raw text; `GOOGLE_SERVICES_JSON_BASE64` is the fallback),
`ARC_KEYSTORE_BASE64`, `ARC_KEYSTORE_PASSWORD`, `ARC_KEY_ALIAS`, `ARC_KEY_PASSWORD`.
`.github/scripts/write-google-services.sh` writes and validates the file (python3: valid JSON with
`package_name` `com.arclife.app`) and never prints it. Missing signing secrets skip the release steps with a
notice. The signed APK is `ARC_LIFE_v<versionName>.apk` in artifact `ARC_LIFE-release-apk`; the 50 MB size
check stays.

**Optional deploy:** `.github/workflows/deploy-firebase.yml` (manual) with the secret `FIREBASE_SERVICE_ACCOUNT`
deploys functions and Firestore rules to `YOUR_PROJECT_ID` (`.firebaserc`). `GROQ_API_KEY` lives in Secret
Manager (`defineSecret`). Step-by-step, with the exact IAM roles: [DEPLOY.md](DEPLOY.md).

**Tests:** `LoginAndCloudAiTest.kt` (email validation, phone error mapping, Remote Config flag, AI fallback),
`AccountRulesTest.kt` (OTP timer and resend limit).
