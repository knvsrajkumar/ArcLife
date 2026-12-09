# ARC LIFE

Cloud-synced personal lifestyle, fitness and routine tracker for Android (works offline too)
(Kotlin · Jetpack Compose · Room · DataStore · WorkManager · AlarmManager).
Sign in with Google, Email or your mobile number (OTP). Data is saved on the phone and synced to your private Firestore account; it works offline too. No ads, no analytics.

**Version 2.1.0** (versionCode 22, database version 8) · Android 8.0+ (minSdk 26) · applicationId `com.arclife.app`

## Guides

| Guide | For |
|---|---|
| [docs/FEATURES_GUIDE.md](docs/FEATURES_GUIDE.md) | What every feature does and the safety/privacy rules. |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) | How to use the app, step by step. |
| [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md) | Architecture, database, migrations, releases, testing. |
| [docs/DEPLOY.md](docs/DEPLOY.md) | Optional browser-only server deploy (Functions + Firestore rules). |

## Status

| Phase | Scope | State |
|---|---|---|
| 1 | Project setup, architecture, database, profile | Done – CI green |
| 2 | Dashboard, diet, workouts, water, sleep | Written – awaiting CI build |
| 3 | Timetable, calendar, reminders, checklists | Written – awaiting CI build |
| 4 | Women's health (private, opt-in), analytics | Written – awaiting CI build |
| 5 | Theme engine, offline ARC Coach assistant | Written – awaiting CI build |
| 6 | Backup & restore (JSON), CSV export, automatic backup | Written – awaiting CI build |
| 7 | App lock: PIN + fingerprint/face, hide in recents | Written – awaiting CI build |
| 8 | GitHub update checker (opt-in) + signed release workflow | Written – awaiting CI build |
| 9 | Migration test, compile review, hardening | Written – awaiting CI build |
| 10 | Guides, 1.0.0 | Written – awaiting CI build |
| 1.1 | Name + gender-only first launch, optional height/weight (DB v5), Women's Health only for Female, export-before-uninstall | Written – awaiting CI build |
| 1.2 A | Design engine, 11 theme packs, Theme Studio, text & fonts, branding (name, logo, launcher presets, pinned shortcut), splash (DB v6) | Written – compiled locally, awaiting CI |
| 1.2 B | Redesign of every screen: glass cards, pill nav, transitions, rings, charts, skeletons, empty states | Written – compiled locally, awaiting CI |
| 1.2 C | Coach chat with action cards and undo, offline command engine, optional online AI (DB v7) | Written – compiled locally, awaiting CI |
| 1.2 D | Adaptive launcher icon, splash, version 1.2.0, release notes, guides | Written – awaiting CI |

### What's new in 1.2.0

- Futuristic redesign of every screen; 11 theme packs (Captain America default) from original vector art; Theme Studio with save/export/import.
- Text & fonts (bundled OFL fonts), custom app name and logo, launcher presets and a custom home-screen shortcut. Android cannot rename the launcher icon at runtime, so these two are the workaround.
- Coach chat: timetables, logging, reminders, theme-by-prompt, rename, with previews and Undo. Online AI is optional and uses your own encrypted key.
- See [docs/release-notes/v1.2.0.md](docs/release-notes/v1.2.0.md).

**Honest note:** phases 2–10 were written on a PC without the Android SDK. The pure-Kotlin rules
(`domain/`, 141 unit tests) were compiled and tested locally. Since 1.2 the whole app is also compiled locally against the real AndroidX libraries and resources are checked with aapt2, but Room's code generation and the APK build still run only in CI. The Android code was reviewed carefully
but is first compiled by GitHub Actions. If a build fails, paste the error back to get it fixed.

## Next steps: get 1.2.0 onto your phone

Stages A–D are committed locally but have not been built in CI or run on a phone yet. Do these in order:

1. **Push:** `git push origin main`.
2. **Wait for the build:** open *Actions → Build ARC LIFE*, newest run (5–10 min).
   - Red: open the failed step, copy the error and send it back. It gets fixed in a `Fix: <what>` commit; push again.
   - Green: continue.
3. **Download** the `ARC_LIFE-release-apk` artifact. If it is missing, the signing secrets are not set
   (see [Signing key](#signing-key-do-this-before-you-rely-on-the-app)); add them and re-run the workflow.
   Do not install the debug APK over your real app.
4. **Back up first:** in the old app on your phone, *Profile → Export my data*.
5. **Install:** copy the APK to the phone, tap it and choose *Update*. Your data stays.
6. **Commit the Room schemas (one time):** download the `room-schemas` artifact from the same run, unzip it into
   `app/schemas/` (the folder doesn't exist yet), then
   `git add app/schemas && git commit -m "Add Room schemas" && git push origin main`.
7. **Test on the phone:** theme packs, app name and logo, launcher presets, Coach chat (try an action and Undo),
   reminders and the app lock. Report anything broken.
8. **Optional: publish a release** so in-app updates work: `git tag v1.2.0 && git push origin v1.2.0`
   (see [Publish a release](#publish-a-release-and-in-app-updates)).

### Known limitations in 1.2.0

- Online AI has not been tested against a live provider.
- Coach Undo works only while the app stays open; chat history is not included in backups.
- The lock keypad does not accept PIN entry from a hardware keyboard.
- Tab screens still show a back arrow.
- Glass cards are translucent only (no real blur).
- Some launchers briefly lose the icon when you switch launcher presets.

## Build the APK with GitHub (no Android Studio needed)

1. Push this repository to GitHub.
2. Open **Actions → Build ARC LIFE** and wait for the green tick (or press **Run workflow**).
3. Open the run → **Artifacts**:
   - `ARC_LIFE-debug-apk`: test build (different key every time).
   - `ARC_LIFE-release-apk`: signed build (only when the signing secrets exist). **Use this one on your phone.**
   - `room-schemas`: unzip into `app/schemas/` and commit (see the developer guide, section 5.1).
4. Copy the `.apk` to your phone and tap it.

If the run is red, open it, copy the error from the failed step and send it back.

## Firebase setup (2.1.0, browser only)

ARC LIFE signs in with **Google**, **Email** or **Mobile number (OTP)** (Firebase Auth), syncs to
Firestore and gets "ARC AI" from Cloud Functions that hold the Groq key. Everything builds on GitHub
Actions; no Android SDK, keytool or Firebase CLI is needed on your PC. **No key, keystore, password
or `google-services.json` is ever committed.**

### 1. Firebase project (once)
1. Create a project at https://console.firebase.google.com.
2. Add an **Android app** with package `com.arclife.app`. Add the **SHA-1 and SHA-256** fingerprints
   (Project settings → Your apps → Add fingerprint). Get them from the **Make release keystore** workflow
   summary (Actions tab). Google sign-in and Phone Auth need them.
3. Authentication → Sign-in method → enable **Google** (pick a support email), **Email/Password** and **Phone**.
4. Phone test number (no SMS, no billing): Authentication → Sign-in method → Phone → **Phone numbers for
   testing** → add `+91 99999 00001` with code `123456`. Use it on the login screen to test.
5. Firestore Database → Create database (production mode, region `asia-south1`).
6. Firestore Database → **Rules** → replace everything with the contents of [`firestore.rules`](firestore.rules) →
   **Publish** (or deploy them with the optional workflow below).
7. Download `google-services.json` **after** step 3 (Google sign-in adds the web client ID to it).
   Open it in Notepad, copy all of it, and save it as the GitHub secret `GOOGLE_SERVICES_JSON`.
8. Optional: Remote Config → add parameter `phone_login_enabled` (Boolean, default `true`). Set it to
   `false` to hide "Continue with Mobile number" (for example when SMS billing isn't set up).

### 2. The 5 GitHub secrets

Repo → Settings → Secrets and variables → Actions → **New repository secret**:

| Secret | Value |
|---|---|
| `GOOGLE_SERVICES_JSON` | the whole `google-services.json` text (raw JSON). `GOOGLE_SERVICES_JSON_BASE64` still works as a fallback. |
| `ARC_KEYSTORE_BASE64` | `keystore-base64.txt` from the **Make release keystore** workflow |
| `ARC_KEYSTORE_PASSWORD` | the keystore password |
| `ARC_KEY_ALIAS` | the key alias |
| `ARC_KEY_PASSWORD` | the key password |

CI writes `app/google-services.json` before Gradle, checks it is valid JSON for `com.arclife.app`, and never
prints it. Without the four signing secrets CI still builds the debug APK and skips the signed release with a
notice. The signed APK is `ARC_LIFE_v<versionName>.apk` in the artifact `ARC_LIFE-release-apk`.

A sixth secret, `FIREBASE_SERVICE_ACCOUNT`, is only for the optional server deploy.

### 3. Server AI (optional, later)
Without the server the app works fully; ARC coach answers from the offline engine and food photo / theme
prompt say "Cloud AI isn't set up yet. Try again later." To deploy from the browser (Blaze plan, budget alert,
`GROQ_API_KEY` in Secret Manager, service account with exact roles, **Deploy Firebase** workflow) follow
**[docs/DEPLOY.md](docs/DEPLOY.md)**. To test AI before that: tap the version number in Settings → About 7
times and enter a personal Groq key in the hidden Developer AI settings.

Functions (region `asia-south1`): `aiChat`, `aiVision`, `aiTheme`, `aiLookup`. Each needs a signed-in
user and enforces daily quotas (free: 15 chat messages, 3 food photos, 3 theme prompts; premium:
high fair-use limits) stored in `users/{uid}/usage/{date}`. Models are in **`functions/src/models.ts`**
(one file to edit; the app shows the same list read-only from `domain/AiModels.kt`). On cold start the
server reads Groq's `/models` and falls back to the next model in a list when one is unavailable.

Server tests run in CI (`functions` job).

### 4. Premium for a user (until payments launch)
Set `plan` (`"premium_monthly"` or `"premium_yearly"`) and `planExpiry` (timestamp) on `users/{uid}` in the
Firestore console. The app and the server both read them; clients can never write these two fields.

## Signing key (do this before you rely on the app)

**No PC tools needed:** run the **Make release keystore (one time)** workflow in the Actions tab. It creates the key
from your password secrets, shows the SHA-1/SHA-256 for Firebase and gives you `keystore-base64.txt` for
`ARC_KEYSTORE_BASE64`. The manual `keytool` steps below are the alternative.

Android only installs an update over the existing app if both are signed with the **same key**.
Debug APKs use a different temporary key every build, so for real use sign every release with one permanent key:

```
keytool -genkeypair -v -keystore arclife-release.jks -alias arclife \
        -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 arclife-release.jks > arclife-release.jks.b64     # Linux / Git Bash
```

Add four **repository secrets** (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `ARC_KEYSTORE_BASE64` | contents of `arclife-release.jks.b64` |
| `ARC_KEYSTORE_PASSWORD` | the keystore password |
| `ARC_KEY_ALIAS` | `arclife` |
| `ARC_KEY_PASSWORD` | the key password |

**Back up `arclife-release.jks` and its passwords somewhere safe outside GitHub.** If you lose them, no future
update can install over your app. Never commit the key (`.gitignore` blocks `*.jks` and `*.b64`).

## Publish a release (and in-app updates)

1. Raise `versionCode` and set `versionName` in `app/build.gradle.kts`. Optionally add `docs/release-notes/vX.Y.Z.md`.
2. Commit and push, then run `git tag vX.Y.Z` and `git push origin vX.Y.Z`.
3. **Release ARC LIFE (signed)** (`.github/workflows/release.yml`) runs:
   1. checks the tag matches versionName;
   2. runs the tests;
   3. builds and verifies the signed APK;
   4. creates a GitHub Release with `ARC_LIFE_vX.Y.Z.apk` and `update.json`.
4. Phones with *Settings → Updates → Check automatically* turned on see an update popup within a day.

The in-app checker reads `https://github.com/<owner>/<repo>/releases/latest/download/update.json`, so **releases
must be public**. With a private code repo, use a separate public repo for releases (developer guide, section 11).

## Project layout

```
app/src/main/java/com/arclife/app/
  ArcLifeApp.kt, ArcActivity.kt
  data/     AppContainer, db/ (Room), repo/, prefs/ (DataStore, biometrics), alarm/, backup/, update/
  domain/   pure Kotlin rules (health, tracking, planner, cycle, analytics, theme, assistant, backup, security, update)
  ui/       ArcApp (navigation), ViewModels, theme/, common/, and one folder per feature
app/src/test/   unit tests (domain + migration schema check)
app/schemas/    Room schema history (commit files from the CI artifact)
.github/workflows/build.yml     CI build
.github/workflows/release.yml   signed release + update.json
docs/           guides and release notes
```

## What's new in 1.1.0

- **First launch asks only for your name and gender** (Female, Male, Other, Prefer not to say).
  Height, weight, date of birth and everything else move to *Profile* and are optional. Home shows
  *"Add your height and weight to see BMI and daily targets"* until they're added.
- **Women's Health only for Female profiles**, and only when its own switch is on (off by default).
  Other genders never see it. Changing gender away from Female asks before hiding (keep or delete) existing cycle data.
- **Export before uninstall:** *Profile → Export my data* and *Uninstall ARC LIFE*. Uninstall works only within
  5 minutes of a checked full export, then opens Android's own uninstall screen. Uninstalling from Android's
  Settings or the home screen can't be intercepted by any app, so export regularly.
- Database version 5: `profile.heightCm` / `currentWeightKg` are nullable (hand-written table-rebuild migration
  that keeps all existing data).

## Data safety rules (kept in every change)

- `applicationId` is `com.arclife.app` forever.
- Every Room schema change needs a hand-written `Migration`; there is no destructive fallback. `MigrationSchemaTest` checks them in CI.
- Android auto-backup is off. ARC LIFE's own backup/export is how you keep data across phones and reinstalls.
- No calorie or weight-loss targets for under-18s or during pregnancy/breastfeeding, and no extreme targets.
- No BMI or calorie targets until height and weight are entered.
- Women's Health exists only for Female profiles, is off by default, and cycle data is never deleted without asking.
- Nutrition values are labelled as estimates.
- Menstrual tracking is off by default and private.
- No personal data is sent anywhere without consent. The only network use is the opt-in update check.
- Wellness guidance only, not medical advice.

## In-app food scan (1.3.0)
Food log > **Scan food** opens a camera screen inside ARC LIFE (CameraX). Nothing opens a
browser, web view or another camera app. Three modes:
- **Meal photo**: the photo is downscaled to 1024 px (long side), sent as JPEG to Groq's
  vision model with the user's own key, and the items come back with editable portions,
  calories, protein, carbs, fat, a confidence level and an "estimate" label.
- **Barcode**: read on the phone (ML Kit), then looked up on Open Food Facts.
- **Nutrition label**: read on the phone (ML Kit text recognition); Groq vision is a fallback.
  Per-100 g values ask "How many grams did you eat?" and scale.

The Groq key is typed in **Settings > AI** and stored with Android Keystore. It is never in
the code, docs, tests, logs or commits; CI fails the build if `gsk_` followed by 20 or more
characters appears anywhere in the repository.

## Character themes and "Use my own image" (1.3.0)
18 packs: Captain America, Iron Man, Thor, Spider-Man, Doctor Strange, Black Panther, Hulk,
Loki, Avengers, Doctor Doom, India, Christmas, Diwali, New Year, Anime, Nature, Minimal Dark
and Minimal Light. Each sets colours, a gradient style (straight, diagonal, cloak drape,
radial, metallic sweep), a font pairing, rounded or angular corners, glow, motion and an
original vector motif and emblem. "Inspired by" means palette and mood only: no logos,
shields, film stills, posters or character images are bundled or downloaded.

Every theme has **My images** slots for an emblem/shield/logo and a background, picked with
the Android Photo Picker, copied into app storage, with fit, crop position and opacity. They
are included in theme exports and backups. **Describe a theme** asks Groq (user's key) for a
validated JSON palette, auto-fixes low contrast and shows Apply / Tweak / Regenerate; without
a key it uses the offline generator. The old star/snow layer is gone; seasonal particles are
off by default and capped at 30 FPS.

## Fonts (1.3.0)
83 SIL OFL fonts are bundled in `app/src/main/assets/fonts/<id>/` (Regular and, where the
family has one, Bold static TTF, 19.5 MB in all), plus Rajdhani, Audiowide and Atkinson
Hyperlegible in `res/font` and the phone's system fonts. All were downloaded as real files
from github.com/google/fonts; each keeps its `OFL.txt` (also in `licenses/fonts`). Fonts load
lazily the first time text uses them. **Text & fonts** has a searchable full-screen picker
(each row in its own typeface, category chips, favourites, recently used, live preview) and
**My fonts** for importing your own .ttf/.otf. Categories include futuristic, display, comic,
condensed and Indian scripts (Devanagari, Tamil, Telugu, Bengali, Gujarati, Gurmukhi).

## App name, logo and home-screen shortcut (1.3.0)
**Settings > App name & logo**: the name is saved in DataStore and shows immediately (no
restart) in the header, splash, notifications, coach chat, About and Settings. **Change logo**
uses the Photo Picker, copies the picture into app storage (downsampled), lets you crop a
circle or rounded square with a preview, and shows it in the header, splash, notifications
(large icon), coach avatar and the shortcut. Android does not let an app rename its own
installed launcher icon, so **Add custom shortcut to home screen** (ShortcutManager
`requestPinShortcut`) is how your own name and logo get onto the home screen; the four
preset launcher icons/names (activity-aliases) remain.

## 1.6: web theme search, text styles, real app name and icon

- **Theme search:** Theme Studio → *Search a theme*, or tell the App coach "Bahubali theme". It uses a silent Groq lookup (web search via `browser_search` when available), returns validated JSON, and builds a brand-new theme. Results are cached in Room. Without a key it works offline.
- **Text styles:** Settings → Text & fonts → *Text styles* (8 presets with live preview).
- **Installed app name and icon:** edit `branding/app_name.txt`, replace `branding/icon.png`, push, and download the new APK from Actions. See [branding/README.md](branding/README.md).
