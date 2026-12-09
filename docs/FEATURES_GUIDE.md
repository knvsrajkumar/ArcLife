# ARC LIFE – Features Guide

ARC LIFE is a cloud-synced Android app for daily health habits, fitness and routines (works offline too).
You sign in with your mobile number; data is saved on the phone and synced to your private cloud account. No ads and no analytics.

This guide lists what the app does, feature by feature, and the safety and privacy rules
behind each one. For step-by-step instructions see `USER_GUIDE.md`.

---

## 1. First launch, profile and body

| Feature | Details |
|---|---|
| First launch | Asks for **only two things**: a name (or nickname) and a gender option: Female, Male, Other or Prefer not to say. Nothing else is asked at first launch. |
| Profile | Everything else is optional and filled in later in *Profile*: height, weight, target weight, date of birth, activity level, fitness experience, diet preference, allergies/restrictions, workout limitations, goals, notes, usual bedtime and wake-up time, water target. |
| Missing height or weight | The app works fully without them. Home shows a card, *"Add your height and weight to see BMI and daily targets"*, that opens your profile. Until then there is no BMI, calorie guide or protein guide. Water uses a general 2000 ml target (or your own), and workout calorie burn is not estimated. |
| Safety flags | "Pregnant or breastfeeding" and "health condition" make the app more careful (see Safety rules). |
| Weight log | Log weight by date with a note; history; delete with confirmation. The latest entry updates the profile weight. |
| BMI | Shown as a screening number with a plain-language band, once height and weight are known. Not shown as a category for under-18s. |
| Daily targets | Water target (automatic or your own), energy estimate and a safe weekly pace, all labelled as estimates. |

## 2. Daily tracking

| Feature | Details |
|---|---|
| Home dashboard | Today's plan, water with a one-tap +250 ml button, food energy, activity, last sleep, weight, optional cycle summary, shortcuts. |
| Food log | Meals (breakfast, lunch, dinner, snack); a built-in list of ~40 common foods filtered by your diet preference; custom foods; servings; energy, protein, carbs and fat. All values are labelled estimates. Daily totals, an energy guide (when the safety rules allow one) and a protein guide for adults. |
| Workouts | Activity type, intensity, duration, title, note. Calorie burn is a MET-based estimate using your weight. Your workout limitations are shown as a reminder. |
| Water | Quick add 150 / 250 / 500 ml or any amount; progress to target; per-entry delete; any day. |
| Sleep | Bedtime, wake time (crossing midnight is handled), quality 1–5, note; 7-day average; age-based recommended range. |

## 3. Planning

| Feature | Details |
|---|---|
| Weekly timetable | Blocks (study, work, gym…) on chosen days; overlap check; the current block is highlighted; "Now / Next" on Home. |
| Calendar | Month view with event dots; timed or all-day events with an optional notification; tap a day to see its events and a summary of what you logged. |
| Reminders | Water, medicine, workout, meal, bedtime or general. Every day, weekdays, weekends, chosen days or one time. Optional repeat every 30 min–4 h within a time window. Water reminders stay quiet once today's target is reached. Exact alarms when allowed, otherwise slightly inexact. Re-armed after reboot, app update, time or time-zone change. |
| Checklists | Daily habits (reset each day, with streaks) and one-off to-dos, in named lists; progress on Home. |

## 4. Women's health (Female profiles only, private, off by default)

- **Only available when your profile gender is Female.** People who chose Male, Other or Prefer not to say never see it: no menu, Home card, backup option, reminder or assistant command.
- Even for Female profiles it stays **off** until you turn on its own switch in Settings.
- If you change your gender away from Female and cycle data exists, the app **asks** whether to keep it (hidden, still on the phone) or delete it. It never deletes cycle data without asking. Changing back to Female shows the section again.
- Turned on only by you, after a privacy explanation.
- Log periods (start/end) and daily flow, symptoms and notes.
- Estimates: cycle day, next period, fertile window, average cycle and period length; notes when cycles are irregular or a period is later than expected.
- Clearly marked as estimates and **not** contraception.
- No predictions while "pregnant or breastfeeding" is set.
- Hidden from Home unless you choose to show it; excluded from backups and never in the CSV export unless you tick it; one-tap "Delete all cycle data".

## 5. Progress and analytics

- 7, 30 or 90 days.
- Water per day with target line and "days target met".
- Food energy per day with your guide line (when one exists).
- Activity minutes, total and percentage of active days, with the general activity guide for your age.
- Sleep hours per night with the low end of your recommended range.
- Weight trend line and change over the period.
- Charts are drawn by the app itself; no data leaves the phone.

## 6. ARC Coach (offline assistant)

- A chat screen that answers from your own logs: water, food, protein, meal ideas (respecting your diet preference), workout ideas (respecting your experience and limitations), sleep tips, weight progress, BMI, today's plan, motivation.
- It is a simple rule-based helper that runs on the phone. It is **not** an online AI and it never sends anything anywhere. The chat is not saved.
- Safety: crisis wording points to emergency help and crisis lines; urgent symptoms point to emergency services; crash diets and extreme targets are refused; no calorie or weight targets for under-18s or during pregnancy/breastfeeding.

## 7. Appearance

- Follow system, light or dark.
- 7 accent colours, contrast-checked for readability (WCAG 4.5:1).
- Material You wallpaper colours on Android 12+.
- Pure-black dark mode for OLED screens.
- Text size: normal, large, extra large.

## 8. Your data: backup, restore and export

- **Backup file** (.json) of everything, saved wherever you choose (phone storage, SD card, cloud-drive app).
- **Restore** with a preview of what's in the file, then:
  - **Merge** adds records you don't have yet and keeps everything you do;
  - **Replace** deletes the current data in those tables first. A safety copy is saved automatically so you can **undo** the restore.
- Backups from a newer app version are refused (update first). Restores run in one transaction, so a damaged file changes nothing.
- **Automatic backup**, daily or weekly, into a folder you choose; the newest 5 copies are kept.
- **CSV export**: one row per day (water, food energy, protein, activity, burn, sleep, weight) for spreadsheets. Safe against spreadsheet formula injection. Never includes cycle data.

### Export before uninstalling

- In *Profile* (bottom of the screen): **Export my data** and **Uninstall ARC LIFE**.
- **Export my data** saves a full backup of everything, including any private cycle data. ARC LIFE then reads the file back to check it really exists and isn't empty.
- **Uninstall ARC LIFE** shows: *"Export your data first. Uninstalling deletes everything on this phone."*
  - The **Uninstall** button in that window stays disabled until a full export has succeeded and been checked in the **last 5 minutes**.
  - *Export my data, then uninstall* does both. After a successful export it opens Android's own uninstall confirmation screen.
- **Limit:** Android does not let any app block or delay uninstalling from the phone's own Settings or by dragging the icon from the home screen. Those routes skip this safety step, so export regularly (or turn on automatic backup).

## 9. App lock and privacy

- Optional PIN (4–8 digits; easy PINs like 1234 or 0000 are refused). Only a salted, slow hash (PBKDF2-SHA256, 100,000 rounds) is stored.
- Fingerprint/face unlock on Android 10+ (the PIN always works too).
- Lock again immediately or after 1, 5 or 15 minutes in the background. Rotating the screen never locks.
- Wrong-PIN protection: after 5 wrong tries, waits of 30 s that double up to 15 minutes.
- "Hide content in recent apps" (also blocks screenshots).
- There is no PIN recovery (the PIN never leaves the phone). Clearing app storage removes local data; sign in again to download your cloud copy.

## 10. Updates

- Optional, **off by default**. When on, the app asks this project's GitHub Releases once a day whether a newer version exists. No personal data is sent. GitHub sees the phone's IP address.
- "Check now" button for a one-off check.
- Update popup with release notes and checksum; Download opens the APK link in your browser; Later; Skip this version.
- Only APK links on this app's own GitHub Releases are trusted.

## 11. Safety rules (apply everywhere)

- No calorie or weight-loss targets for people under 18.
- No calorie or weight-loss targets during pregnancy or breastfeeding.
- No BMI, calorie or weight targets until both height and weight are in the profile.
- No weight-loss plan when BMI is already below the typical range, or when the target would be below it.
- No extreme targets: energy never below 1200 kcal/day, weight loss at most about 0.5 kg (or 1% of body weight) per week, gain about 0.25 kg per week.
- Every nutrition, calorie-burn and cycle figure is labelled as an estimate.
- General wellness guidance only, not medical advice. Health conditions trigger "check with your doctor" notes.
- No personal data is sent anywhere without your consent. The only network request the app can make is the opt-in update check.

## 12. Permissions

| Permission | Why |
|---|---|
| Notifications | Reminder and event notifications. Asked when you add a reminder. |
| Alarms & reminders (exact alarms) | So reminders fire on the exact minute. Optional. |
| Run at startup | Re-arm reminders after the phone restarts. |
| Vibrate | Reminder notifications. |
| Biometrics | Fingerprint/face unlock, only if you turn it on. |
| Internet | Only for the opt-in update check. |
| Request to delete packages | Lets *Profile → Uninstall ARC LIFE* open Android's own uninstall confirmation, only after a checked export. ARC LIFE can never uninstall anything by itself. |

ARC LIFE does not use location, contacts, camera, microphone or the phone's files beyond the ones you pick.

## Version 1.2 additions

### Design system
Every screen reads design tokens (colours, gradients, glow, glass, blur, corners, elevation,
spacing, motion, typography) from the active theme. Text and accent colours are checked for
WCAG contrast automatically. Animations follow the phone's "Remove animations" setting.

### Theme packs and Theme Studio
Captain America (default), Iron Man, Thor, Spider-Man, Doctor Strange, Black Panther, Avengers,
Anime, Nature, Minimal Dark, Minimal Light. Packs are inspired by palettes, geometry and mood
only; all emblems, motifs and icons are original vector art (no logos, shields or characters).
Theme Studio: live preview, edit every token, save many themes, switch any time, export or
import .arctheme files.

### Branding
Custom app name (header, splash, notifications, chat) and a logo from the gallery, cropped to a
circle or rounded square. Limitation: Android does not let apps rename their launcher icon at
runtime. ARC LIFE offers four built-in launcher presets (activity-aliases) and an
"Add custom shortcut to home screen" button that pins a shortcut with your own name and logo.

### Text customisation
Body and heading font (Rajdhani, Audiowide, Atkinson Hyperlegible, all SIL OFL, or system
fonts), size, weight, letter spacing, line height and text colours, applied app-wide.

### Coach chat
Offline command engine with fuzzy matching and clarifying questions. It creates or changes a
weekly timetable, changes one slot, clears a day, cancels a date, logs meals, water and workouts,
adds reminders, events and habits, shows progress, exports data, generates themes from words,
renames the app, opens the logo picker and changes text size. Every change is previewed in an
action card (Apply / Edit / Regenerate / Cancel) and can be undone. Optional online AI uses the
user's own key (encrypted with Android Keystore), shows what is sent and the possible cost, and
never sends cycle data. The chat never mentions Women's Health.

### In-app food scan
Camera preview, capture, gallery pick (Android Photo Picker) and retake, all inside the app.
Meal photos go to Groq vision (user's key); barcodes and labels are read on the phone with
ML Kit, barcodes looked up on Open Food Facts. Results are editable (name, pieces or grams),
show kcal, protein, carbs, fat, confidence and an "estimate" label, and save with one tap.
No key or no internet shows a friendly message with manual entry and the offline food list.
Clear messages for 401 (bad key), 429 (rate limit), timeout and unreadable images.

### Character themes (1.3.0)
Hulk, Loki, Doctor Doom (dark gunmetal, deep emerald, metallic accents, cloak gradient,
original angular mask motif), India, Christmas, Diwali and New Year join the earlier packs
(18 in all). Packs set colours, gradient style, typography pairing, corner style (rounded or
angular), glow, motion level, motif and emblem, restyling every screen. "My images" adds the
user's own emblem and background per theme (fit, crop, opacity; kept in export and backup).
"Describe a theme" uses Groq silently in the app and falls back to the offline generator.
Seasonal particles (snow, sparks, confetti, embers, petals) are off by default, 30 FPS max.

### Fonts (1.3.0)
About 88 choices: 81 bundled SIL OFL families, 3 original bundled fonts and 3 system fonts.
Searchable picker with every row drawn in its own typeface, category chips (futuristic,
display, comic, condensed, sans, serif, handwriting, mono, Indian scripts, My fonts),
favourites, recently used and a live preview. Import your own .ttf/.otf under My fonts.
Settings > About lists every font with its copyright; tap one to read its OFL.txt.

### App name, logo and shortcut (1.3.0)
Name and logo update live everywhere (header, splash, notifications with the logo as large
icon, coach chat, About, Settings, pinned shortcut). The installed launcher icon can't be
renamed by Android apps, so the pinned shortcut carries your own name and logo; the preset
launcher icons stay available.

## Web theme search (1.6)
Type any title or idea; the app returns a fresh theme with a description, the elements it found, colours, gradient, glow, fonts from the bundled set, corner style, motion, an original pattern (geometric, ornate, royal, stone, metal, fire, storm, web, stars, nature, floral, ice, festive, scales, stripes, dots or minimal) and a mood. The result card says where it came from: *Based on a web search*, *Based on AI knowledge* or *Made offline from keywords*. Your own emblem and background pictures can be added right in the preview. No web images are used.

## Text styles (1.6)
Cinematic, Bold Hero, Elegant, Futuristic, Comic, Clean, Royal and Handwritten. Each style sets a font pairing, size, weight, letter spacing and line height. Colours stay yours.

## App name and icon (1.6)
- **In the app (instant):** the custom name shows on every screen, in notifications and in the chat. *Add to home screen* makes a shortcut with your name and gallery picture.
- **Installed app (rebuild):** `branding/app_name.txt` and `branding/icon.png`. CI builds the real launcher name and icon from them.

## 2.0.0 features

| Area | What it does |
|---|---|
| Login | Firebase Phone Auth: country picker (India first), number validation, 6-digit OTP with SMS auto-read, 30 s resend timer, clear errors, sign-out. Shown after the splash. People updating from 1.x with local data may "Use offline for now". |
| Cloud sync | Firestore `users/{uid}` (profile, plan) + subcollections food, water, workouts, sleep, weight, timetable, calendar, reminders, checklist, checklist_checks, themes, settings. Three-way merge by record hash, so edits and deletions travel both ways. Status, Sync now and Sign out in Settings > Account & cloud sync. Cycle data only with "Sync cycle data". |
| ARC AI | Callable functions aiChat / aiVision / aiTheme / aiLookup (asia-south1). Free: 15 chats, 3 food photos, 3 theme prompts a day; Premium: fair use. Model list in `functions/src/models.ts` with automatic fallback. |
| ARC coach | Clear commands are handled on the phone (instant, free, offline). Open questions go to ARC with 15 app tools; changes become Apply / Edit / Cancel cards, and the result is sent back so ARC confirms. Context = last 10 messages + (with consent) today's summary and goals. Never cycle data. |
| Developer AI settings | 7 taps on the version in About. Personal Groq test key, model overrides, and (debug builds only) "Grant premium for testing". |
| Premium | Free / Monthly (₹99 / $1) / Yearly (₹899 / $9) in `domain/Plans.kt`. INR for India, USD elsewhere, manual switch. Demo checkout (no money, no card details) until Razorpay; see docs/PAYMENTS_TODO.md. Entitlement from `users/{uid}.plan` + `planExpiry` (server-only fields). Premium theme packs show a lock badge and open the paywall. |
| Themes | Marvel-inspired packs with exact palettes (names end in "-inspired"); new: Thanos, Scarlet Witch, Black Widow, Wolverine, Deadpool, Captain Marvel, Ant-Man, Groot, Venom. Premium: Dark Aesthetic, Pastel Dream, Mind Garden, Golden Hour. |
| Food scanning | Up to 3 photos; centre crop, auto levels, 1280 px, JPEG 85. Items matched to the bundled food list first ("Database"), AI numbers otherwise ("AI estimate"). Portion units: piece, katori (150 g), cup, plate, grams; learned typical portions. |
| Fonts | 81 bundled OFL fonts in one searchable box (about 60 % of the screen), each drawn in its own typeface. |
| Widget | Today's water and calories, +250 ml and Log food, coloured by the current theme. |
| Morning briefing | ARC's 2-line plan at a time you choose (Settings > Morning briefing). |
