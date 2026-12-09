#!/usr/bin/env bash
# Generates the REAL launcher icon from branding/icon.png before the Gradle build (CI only).
# The app name comes from branding/app_name.txt and is read by app/build.gradle.kts.
# Generated files are written into the build workspace only; they are never committed.
set -euo pipefail

ICON="branding/icon.png"
RES="app/src/main/res"

if [ ! -f "$ICON" ]; then
  echo "No branding/icon.png: keeping the built-in vector icon."
  exit 0
fi

DEFAULT_SUM="$(tr -d ' \r\n' < branding/.default-icon.sha256 2>/dev/null || true)"
CURRENT_SUM="$(sha256sum "$ICON" | cut -d' ' -f1)"
if [ "$CURRENT_SUM" = "$DEFAULT_SUM" ]; then
  echo "branding/icon.png is the default icon: keeping the built-in vector icon (sharper, with themed monochrome)."
  exit 0
fi

if command -v magick >/dev/null 2>&1; then
  IM="magick"
elif command -v convert >/dev/null 2>&1; then
  IM="convert"
else
  echo "Installing ImageMagick..."
  sudo apt-get update -qq
  sudo apt-get install -y -qq imagemagick
  IM="convert"
fi

BG="$(tr -d ' \r\n' < branding/icon_background.txt 2>/dev/null || true)"
case "$BG" in
  \#[0-9A-Fa-f][0-9A-Fa-f][0-9A-Fa-f][0-9A-Fa-f][0-9A-Fa-f][0-9A-Fa-f]) ;;
  *) BG="#0A1630" ;;
esac

# density  legacy-size  adaptive-size (108dp)
for row in "mdpi 48 108" "hdpi 72 162" "xhdpi 96 216" "xxhdpi 144 324" "xxxhdpi 192 432"; do
  set -- $row
  d="$1"; s="$2"; a="$3"
  inner=$(( a / 2 ))   # 25% padding on every side keeps the picture inside the 66dp safe zone
  out="$RES/mipmap-$d"
  mkdir -p "$out"
  # Legacy square icon (cropped to fill).
  "$IM" "$ICON" -resize "${s}x${s}^" -gravity center -extent "${s}x${s}" "$out/ic_launcher.png"
  # Legacy round icon.
  "$IM" "$ICON" -resize "${s}x${s}^" -gravity center -extent "${s}x${s}" -alpha set \
    \( -size "${s}x${s}" xc:none -fill white -draw "circle $(( s / 2 )),$(( s / 2 )) $(( s / 2 )),0" \) \
    -compose DstIn -composite "$out/ic_launcher_round.png"
  # Adaptive foreground: the picture centred with 25% transparent padding.
  "$IM" "$ICON" -resize "${inner}x${inner}" -background none -gravity center -extent "${a}x${a}" "$out/ic_launcher_fg_custom.png"
done

cat > "$RES/values/branding_icon.xml" <<EOF
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="arc_custom_icon_background">$BG</color>
</resources>
EOF

for name in ic_launcher ic_launcher_round; do
  cat > "$RES/mipmap-anydpi-v26/$name.xml" <<'EOF'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/arc_custom_icon_background" />
    <foreground android:drawable="@mipmap/ic_launcher_fg_custom" />
</adaptive-icon>
EOF
done

echo "Launcher icon generated from branding/icon.png (background $BG)."
