# ARC LIFE – User Guide

Welcome to ARC LIFE, your private daily health, fitness and routine tracker.
Everything you enter stays on your phone.

> ARC LIFE gives general wellness guidance and **estimates**. It is not medical advice.
> If something feels wrong with your health, talk to a doctor.

---

## 1. Installing

1. Get the file `ARC_LIFE_vX.Y.Z.apk` (from the project's GitHub **Releases** page, or from the person who shared it).
2. Open it on your phone. If Android asks, allow **Install unknown apps** for your browser or file manager.
3. Tap **Install**.

**Updating:** first export your data (*Profile → Export my data*) to be safe, then install the newer APK over the old one and choose *Update*. Your data stays. Use the same kind of APK each time
(the signed "release" APK). A test ("debug") APK can't be installed over a release one and the other way round.

**Before uninstalling:** use *Profile → Uninstall ARC LIFE*, which makes you export first (section 9). Uninstalling deletes all ARC LIFE data.

## 1a. Signing in

After the splash screen ARC LIFE asks you to sign in once. Pick any of the three:

- **Continue with Google**: choose your Google account in the pop-up. Fastest.
- **Continue with Email**: type your email and password and tap **Sign in**. New here? Tap
  **Create account** (at least 8 characters with a letter and a number). Forgot it? Type your email and
  tap **Forgot password**; a reset link arrives by email (check spam).
- **Continue with Mobile number**: +91 is filled in. Type your number, tap **Send code**; the SMS code
  is usually read automatically. You can resend after 60 seconds, up to 3 times. If you see
  "Mobile OTP isn't available right now", use Google or Email instead.

**Testing:** the app owner can add a test number in Firebase (for example `+91 99999 00001` with code
`123456`). It signs in without a real SMS.

**Restore from backup** on the same screen imports a backup file before you sign in.

**One account, several ways in:** *Settings → Account & cloud sync → Link Google / Link Email / Link Phone*
lets you sign in to the same account with another method later. If you see "This email is already used
with another sign-in method", sign in with that method first, then link the new one there.

**Sign out / Delete account:** both are in *Settings → Account & cloud sync*. Delete account asks you to
confirm it's you (password, Google or SMS code), then permanently deletes your cloud data and the
account. The data on this phone stays until you erase it.

**ARC AI not set up yet?** If you see "Cloud AI isn't set up yet. Try again later." on a food photo or
theme prompt, the server isn't deployed. ARC Coach still answers with its offline engine.

## 2. First start: just two questions

The first time you open ARC LIFE it asks for only two things:

1. **Your name or nickname.**
2. **Gender:** tap one of *Female*, *Male*, *Other* or *Prefer not to say*. Gender is only used to choose a
   calorie formula and to offer the optional Women's Health section (only for Female).

Tap **Start using ARC LIFE** and you're in. You can log water, food, workouts, sleep, plans and habits straight away.

### Your profile (fill in any time)

Height, weight and everything else are optional. Open *Home → person icon* to add them whenever you like.
Until you add height and weight, Home shows a card saying **"Add your height and weight to see BMI and daily targets"**.
Tap it to go to your profile.

- **Height and weight** turn on BMI, the calorie guide, the protein guide and workout calorie estimates.
- **Date of birth** makes estimates more accurate and turns on age-appropriate guidance.
- **Target weight** turns on a safe-pace estimate.
- **Diet preference** filters the food list and meal ideas.
- **Workout limitations** (e.g. "knee pain") are shown when you log workouts and used by ARC Coach.
- **Pregnant or breastfeeding** and **health condition** make the app more careful. For example, it gives no calorie targets during pregnancy.

## 3. Home

The Home screen shows today at a glance. Tap any card to open it.

- **Today's plan:** what's on your timetable now and next, today's events, habits done. Buttons open Timetable, Calendar, Reminders and Checklists.
- **Water:** progress and a quick **+250 ml** button.
- **Food, Workouts, Sleep, Weight & body**.
- **ARC Coach** and **Progress & analytics** buttons.
- Top right: **person** = edit profile, **gear** = Settings.

## 4. Logging your day

### Food
*Home → Food card → Add food.*
1. Choose the meal.
2. Type in **Search common foods** and tap a result. This fills in the values. Or type your own food and values.
3. Set **Servings** (e.g. 1.5) and tap **Save**.

The top card shows the day's energy, protein, carbs and fat. Where it's safe to do so, it also shows an energy guide and a protein guide.
Use the arrows to see other days. Tap the bin icon to delete an entry.

### Workouts
*Home → Workouts → Log workout.* Pick the activity, intensity and minutes; the estimated burn updates as you type.

### Water
*Home → Water.* Tap +150, +250 or +500, or type any amount. Tap the bin icon to remove a mistake.

### Sleep
*Home → Sleep → Log sleep.* Set the day you woke up, bedtime, wake-up time and how well you slept.

### Weight
*Home → Weight & body → Log weight.* You also get BMI (as a screening number only), daily targets and your weight history.

## 5. Planning

### Weekly timetable
*Home → Timetable.* Pick a day at the top, then **Add block**. You can repeat a block on several days at once.
ARC LIFE warns you if blocks overlap. Tap a block to edit it.

### Calendar
*Home → Calendar.* Move between months with the arrows and tap a day. **Add event** creates a timed or all-day event.
Tick **Notify me at the start time** to get a notification.

### Reminders
*Home → Reminders → Add reminder.*
1. Choose a type (Drink water, Medicine, Workout, Meal, Bedtime or General). The title fills in for you.
2. Choose **Repeat**: every day, weekdays, weekends, chosen days, or one time.
3. Optional: **Repeat during the day**, e.g. every 2 hours from 8:00 to 20:00. That suits water reminders.
4. **Save.** Use the switch to pause a reminder without deleting it.

If ARC LIFE shows **Notifications are off**, tap **Allow notifications**.
If it shows **Reminders may be a little late**, tap **Open setting** and allow *Alarms & reminders*.
Some phones (e.g. some Xiaomi, Oppo, Vivo, Samsung models) also need ARC LIFE set to *No restrictions*
under Battery settings for reminders to be reliable.

### Checklists
*Home → Checklists → Add item.* Tick **Repeat daily** for habits (they reset every day and build a streak).
Untick it for one-off to-dos. Use list names such as "Morning" or "Shopping".

## 6. Women's health (Female profiles only, optional and private)

This section only exists if your profile gender is **Female**. Otherwise you won't see it anywhere in the app.
Even then, cycle tracking is **off** until you turn it on: *Settings → Women's health → Cycle tracking*.

If you later change your gender in your profile and you have cycle data, ARC LIFE asks what to do:
- **Keep it hidden** leaves it on the phone, out of sight. It comes back if you choose Female again.
- **Delete it** removes it permanently.

- **Period started… / Period ended…** log today or another date. **Add past period** fills in history.
- **Daily log:** flow, symptoms and notes for any day.
- **Overview:** cycle day, estimated next period and fertile window. Estimates get better after about 3 logged periods.
  **They are not contraception.**
- Nothing appears on Home unless you turn on *Show cycle summary on Home*.
- *Delete all cycle data* removes it permanently.

## 7. Progress & analytics

*Home → Progress & analytics.* Choose 7, 30 or 90 days to see charts for water, food energy, activity, sleep and weight.
Dashed lines show your targets or guides. Days you didn't log count as zero, so keep logging for accurate charts.

## 8. ARC Coach

*Home → ARC Coach.* Ask things like "How am I doing today?", "Water status", "Meal ideas", "Suggest a workout" or
"Sleep tips", or tap a suggestion. ARC Coach is a simple helper that runs on your phone and reads your own logs.
It is **not** an online AI, it sends nothing anywhere, and the chat isn't saved.

## 9. Backups – please read

All your data lives only on this phone. To keep it safe:

- **Save a backup:** *Settings → Backup & restore → Save backup…* and pick a place, ideally a cloud-drive folder or your computer.
  Tick *Include private cycle data* only if you want it in the file.
- **Automatic backup:** *Choose folder and turn on*. ARC LIFE then saves a copy daily or weekly and keeps the newest 5.
- **Restore:** *Choose backup file…*. You'll see what's inside, then pick:
  - **Merge** adds what's missing and keeps what you have. This is the safe choice.
  - **Replace** swaps your current data for the backup. A copy of your current data is saved first, so **Undo last restore** can bring it back.
- **Spreadsheet export:** *Export daily summary (CSV)* gives one row per day for Excel or Google Sheets.

**Moving to a new phone:** save a backup, install ARC LIFE on the new phone, set up a profile, then **Restore → Replace**.

### Before you uninstall: export your data

Uninstalling ARC LIFE deletes **everything** it stored on the phone. To uninstall safely:

1. Open *Home → person icon* (your profile) and scroll to the bottom, **Your data**.
2. Tap **Uninstall ARC LIFE**. A window says: *"Export your data first. Uninstalling deletes everything on this phone."*
3. Tap **Export my data, then uninstall**, choose where to save the file (a cloud-drive folder or your computer is best), and tap *Save*.
4. ARC LIFE checks that the file was really saved, then opens Android's own *"Do you want to uninstall this app?"* screen. Tap **OK** to finish.

The **Uninstall** button in that window only works within 5 minutes of a checked export.
You can also tap **Export my data** on its own at any time.

> **Important:** Android does not let any app stop you from uninstalling it from the phone's **Settings → Apps**
> or by dragging the icon to *Uninstall* on the home screen. ARC LIFE cannot see or interrupt that, so if you
> uninstall that way your data is gone unless you exported it first. Keep regular backups (section 9).

## 10. App lock

*Settings → App lock & privacy → Set a PIN.*

- Choose 4–8 digits. Easy PINs such as 1234 or 0000 aren't allowed.
- Turn on **Unlock with fingerprint / face** if offered (Android 10+).
- Choose when to **lock again**: immediately or after 1, 5 or 15 minutes away.
- **Hide content in recent apps** also blocks screenshots.

**Forgot your PIN?** There's no PIN recovery. Clear the app's storage, sign in again (Google, Email or your number), and your cloud copy comes back.
The only way in is Android Settings → Apps → ARC LIFE → Storage → **Clear storage**, which deletes everything.
Then restore your latest backup. This is another reason to keep backups.

## 11. Appearance

*Settings → Appearance:* light, dark or follow the system; accent colour; wallpaper colours (Android 12+);
pure black in dark mode; text size.

## 12. Updates

*Settings → Updates.* Turn on **Check for updates automatically**, or tap **Check now**.
When an update exists, a popup shows what's new:

- **Download** opens the APK in your browser. Open it to install over your current app.
- **Later** asks again next time.
- **Skip this version** stops asking about that version.

Update checks are off by default. They only ask GitHub whether a newer release exists, and send no personal data.

## 13. Privacy summary

- Cloud-synced to your private account (works offline too). No ads, no analytics, no tracking.
- Data is stored only on your phone and is not included in Google cloud backups.
- The app only connects to the internet for the update check, and only if you turn it on or tap Check now.
- Backup files contain your data in readable form. Keep them somewhere private.

## 14. Troubleshooting

| Problem | What to do |
|---|---|
| "App not installed" when updating | The new APK was signed differently (e.g. debug vs release). Make a backup, uninstall, install the new APK, then restore. |
| Reminders don't arrive | Allow notifications and *Alarms & reminders*; set battery usage to *No restrictions*; open ARC LIFE once after a phone restart. |
| Water reminder didn't ring | It stays quiet once today's water target is reached. |
| "Add your height and weight" card on Home | Add both in your profile to see BMI and daily targets. Everything else works without them. |
| Can't find Women's health | It only exists when your profile gender is Female, and must be switched on in Settings. |
| Uninstall button is greyed out | Export your data first; the button works for 5 minutes after a checked export. |
| No calorie target shown | This is a safety rule: no height/weight yet, under 18, pregnant or breastfeeding, no date of birth set for a weight-loss target, or BMI/target below the typical range. |
| Cycle predictions seem off | Log at least 3 periods. Irregular cycles make predictions less reliable. |
| "Check for updates" fails | Check your internet connection. Releases must be public on GitHub. |
| Restore says "made by a newer ARC LIFE" | Update the app first, then restore. |

## New in 1.2

**Change the look:** Settings > Theme Studio. Tap a pack to preview it, adjust colours, glow,
glass, corners and motion, then tap Apply. Use Save... to keep your own versions and the File
tab to export or import a theme.

**Text & fonts:** Settings > Text & fonts. Changes apply as soon as you let go of a slider.

**Your app name and logo:** Settings > App name & logo. Type a name and tap Save name; pick a
picture and crop it for your logo. Android does not allow apps to rename their icon in the app
drawer, so choose one of the launcher presets there, or tap "Add custom shortcut to home screen"
to get a home-screen shortcut with your own name and logo (your launcher asks you to confirm).
After switching launcher presets the old icon may disappear from your home screen; find the app
in the app drawer.

**Coach chat:** tap Coach in the bottom bar. Examples:
- "make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm"
- "move gym to 7am on Monday", "clear Sunday", "cancel 12 March"
- "log 500 ml water", "I ran for 30 minutes", "add 2 eggs for breakfast"
- "Captain America theme, darker steel, more glow, bigger text"
- "rename the app to Fit Hub", "make the text bigger", "undo last action"

Nothing changes until you tap Apply on the preview card, and "undo last action" reverses it.
Online AI is optional: Coach > settings icon to add your own provider key (read the
disclosure first; your provider may charge you).

## Scanning food
1. Open **Food log** and tap **Scan food: photo, barcode or label**.
2. Pick a mode: **Meal photo**, **Barcode** or **Nutrition label**. Allow the camera, or tap
   **Pick from gallery**.
3. Tap the round button. You'll see "Analysing..." and then the result.
4. Fix the food name and the amount ("How many pieces / grams?"); the numbers update.
   For packaged food, type how many grams you ate.
5. Tap **Save to food log**.

Meal photos need your own Groq key: **Settings > AI > Groq key**. Without a key or internet,
use **Enter by hand** or **Offline food list**. All values are estimates.

## Themes and your own images
- **Settings > Theme Studio**: tap a pack, then **Apply**. The pack's fonts are applied too;
  your text size stays the same.
- **Describe a theme**: type "Doctor Doom green theme", "Thor stormy" or "India", then
  **Generate**. Choose **Apply**, **Tweak** (opens it in the editor) or **Regenerate**.
- **My images** tab: **Choose from gallery** for an emblem/shield/logo or a background. Set
  fit, which part to keep when cropping, and opacity. Then **Apply**.
- **Effects** tab: gradient style and optional seasonal particles (off by default).

## Fonts
**Settings > Text & fonts > Body font / Heading font** opens the font picker. Search by name
or script ("tamil", "devanagari"), filter with the chips, tap ☆ to keep favourites, tap a
font to preview it, then **Use this font**. Under **My fonts**, **Import font** adds your own
.ttf or .otf file (it stays on this phone; only import fonts you may use).

## Your app name and logo
**Settings > App name & logo**: type a name and tap **Save name**. Tap **Change logo**, pick
a picture, crop it (circle or rounded square) and save. To put your name and logo on the home
screen, tap **Add custom shortcut to home screen**: Android doesn't allow renaming the
installed app icon itself, so this shortcut is the way. Preset launcher icons are still there.

## Chat Coach (1.4)
Open the **Coach** tab and choose:
- **Chat directly**: type anything. Tap the pencil for a new conversation. Tap **+** to ask about a photo (needs a Groq key).
- **Go with options**: pick Writing, Coding, Learning and more, or the offline **App coach** that edits your plan and logs.

AI answers need a key: **Settings > AI**. Paste a Groq key (free at console.groq.com) or set up your own provider. Keys are stored encrypted on the phone.

## Movie themes
Settings > **Movie themes & Theme Studio**. Tap a tile to apply it to the whole app. For any other title, type it in the AI box (for example "Barbie" or "Harry Potter") and tap Generate.

## Search a theme (1.6)
1. Settings → Movie themes & Theme Studio → **Search a theme**.
2. Type a movie, series, character, festival or idea (for example "Bahubali Kattappa") and tap **Search theme**.
3. Check the preview. Then tap **Apply**, **Tweak**, **Regenerate**, **Save as my theme** (it goes to My themes), or add your own emblem or background picture.

Web search needs a Groq key (Settings → AI (Groq)). Without one, or offline, the theme is made from your words on the phone.

## Text styles (1.6)
Settings → Text & fonts → **Text styles**. Tap a style to preview it at the top of the screen, then **Apply** or **Undo**. In the App coach you can also say "use royal style" or "font michroma bigger".

## Changing the installed app name and icon (1.6)
1. On GitHub, open the `branding` folder.
2. Replace `icon.png` with your square picture (512 × 512 or larger).
3. Edit `app_name.txt` and type the new name.
4. Commit (push), wait for the **Build APK** action, download the APK, and install it over the old one. Your data stays.

To change only what's on your home screen, without rebuilding, use App name & logo → **Add to home screen**.

## 1.7
- **Theme from a picture:** Theme Studio → Search a theme → **Theme from my image**.
- **Font from the web:** Text & fonts → choose a font → type a name like "Orbitron" (or paste a .ttf link) → **Get** → **Use this font**.
- **Alarm sounds:** Settings → **Alarm & notification sounds** → pick a built-in tone or a phone sound → **Send a test reminder**.
- **Your installed name and icon:** App name & logo → **Save icon for rebuild** → put `icon.png` and your name (`app_name.txt`) in the repo's `branding/` folder → push → install the new APK. The APK file is named after your app.

## New in 2.0

1. **Sign in**: after the splash, enter your mobile number (India +91 is preselected), tap *Send code*, and type the 6-digit SMS code (it often fills in by itself). *Resend* unlocks after 30 seconds.
2. **Sync**: Settings > Account & cloud sync shows when you last synced. Tap *Sync now* any time. Cycle data stays on your phone unless you switch on *Sync cycle data*.
3. **ARC**: open the Coach tab and tap a suggestion (*Plan my day*, *Log lunch*, *Water reminder every 30 min*, *Change theme*) or type. When ARC wants to change something you'll see a card: *Apply*, *Edit* or *Cancel*.
4. **Premium**: Settings > Premium compares plans. Payments are launching soon; *Subscribe* opens a demo checkout that charges nothing. Turn on *Notify me* to hear when payments launch.
5. **Widget**: long-press your home screen > Widgets > ARC LIFE.
6. **Morning briefing**: Settings > Morning briefing, pick a time.
