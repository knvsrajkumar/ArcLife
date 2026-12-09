# App size

CI fails any release APK over **50 MB** and prints the APK size plus its 15 largest files in the
job summary (build.yml and release.yml, step "Check release APK size").

## Expected size (2.0.1)

About **25 to 32 MB** for the release APK (arm64-v8a + armeabi-v7a). The biggest parts are the
81 bundled fonts (about 20 MB on disk, about 9 MB compressed inside the APK), Firebase and
CameraX code. The exact number is in the job summary of the next CI run.

## What was removed in 2.0.1

- Bundled ML Kit models. Barcode and label reading now use the unbundled Google Play services
  models (downloaded once by Play services). Without Play services the app says so and offers
  meal photo or manual entry.
- Library translations other than English and Hindi (`resourceConfigurations`).
- META-INF licence/version files, Kotlin metadata and the coroutines debug probe.
- Two duplicate font families: Fira Sans Condensed and Barlow Condensed (Fira Sans and Barlow
  stay). A saved theme that used them falls back to the system sans font.
- The unused Anthropic provider branch in the AI client.

Already in place before 2.0.1: R8 minify + resource shrinking, x86/x86_64 libraries dropped,
fonts Regular and Bold only, fonts stored compressed.

## Keeping the app small

- Check the "Release APK size" job summary on every pull request.
- New fonts: Regular and Bold TTF only, Latin-only where possible, and add the OFL file.
- New images: WebP or vector drawables, no larger than they are shown.
- New libraries: prefer Play-services (unbundled) versions of ML/vision libraries.
- Keep `-keep class com.arclife.app.** { *; }` unless every reflection path is covered.

## R8 safety checklist

`ReleaseShrinkRulesTest` checks the keep rules for Room, JSON data classes, Firebase login,
the food scan (ML Kit + CameraX), saved enums, fonts and theme packs. Then smoke-test a
**release** build on a phone:

1. Open the app: today screen loads, existing habits/water/food entries are there (Room).
2. Settings > Account: sign in with Google/email, sign out, sign in again (Firebase Auth); sync.
3. Food > scan a barcode, scan a nutrition label, take a meal photo (CameraX, ML Kit, AI JSON).
4. Settings > Theme: switch a character pack and a premium pack; restart the app; theme stays.
5. Settings > Fonts: open the picker, search, pick 3 fonts including an Indian script font.
6. Assistant: send a message and get a reply (server AI JSON).
7. Export/backup and import (JSON parsing).
8. Home-screen widget: add it, tap +250 ml.
9. Settings > About > Licences: font licences list opens.
10. Check for updates (update.json parsing).
