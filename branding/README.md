# Branding: the real installed app name and icon

Android sets an installed app's name and icon from the APK when you install it. The app can't
rename itself or swap its own icon at runtime. To change the real name and icon, edit the files
in this folder and let GitHub Actions build a new APK.

| File | What it does |
| --- | --- |
| `app_name.txt` | The name under the icon in your launcher (default `arc life`, up to 30 characters). |
| `icon.png` | The launcher icon. Square PNG, at least 512 × 512. Keep the important part in the middle. |
| `icon_background.txt` | Colour behind the icon on Android 8+ adaptive icons, for example `#0A1630`. |
| `apply-branding.sh` | Run by CI before the build. Turns `icon.png` into all the launcher icon sizes. |
| `.default-icon.sha256` | Fingerprint of the default icon. While `icon.png` is unchanged, the sharper built-in vector icon is kept. |

## Step by step

1. Replace `branding/icon.png` with your picture (square PNG, 512 × 512 or larger).
2. Edit `branding/app_name.txt` and type the new name on the first line.
3. Optionally, set the background colour in `branding/icon_background.txt`.
4. Commit and push.
5. Open the repository's **Actions** tab, wait for **Build APK** to finish, and download the new APK.
6. Install it over the old app. Your data stays, because the package id doesn't change.

The icon is generated in mdpi, hdpi, xhdpi, xxhdpi and xxxhdpi sizes, as square and round legacy
icons, plus an adaptive foreground with 25% padding on every side so launchers never clip it.
The generated files exist only inside the CI build and are never committed.

If you run `branding/apply-branding.sh` on your own computer, it overwrites
`app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml`. Undo that with
`git checkout app/src/main/res` before committing.

## In-app name and shortcut (no rebuild)

Inside the app, go to **Settings → App name & logo**. The custom name shows on every screen, in
notifications and in the chat straight away. **Add to home screen** creates a shortcut with your
name and a picture from your gallery. The installed icon in the app drawer stays as built.
