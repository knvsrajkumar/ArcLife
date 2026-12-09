#!/usr/bin/env bash
# Writes app/google-services.json from GitHub secrets. The file is never printed.
#   GOOGLE_SERVICES_JSON         raw JSON text (preferred)
#   GOOGLE_SERVICES_JSON_BASE64  base64 of the same file (fallback)
set -euo pipefail
OUT=app/google-services.json
if [ -n "${GOOGLE_SERVICES_JSON:-}" ]; then
  printf '%s' "$GOOGLE_SERVICES_JSON" > "$OUT"
elif [ -n "${GOOGLE_SERVICES_JSON_BASE64:-}" ]; then
  if ! printf '%s' "$GOOGLE_SERVICES_JSON_BASE64" | base64 -d > "$OUT" 2>/dev/null; then
    echo "::error::GOOGLE_SERVICES_JSON_BASE64 is not valid base64. Add the GOOGLE_SERVICES_JSON secret (paste the raw file text)."
    rm -f "$OUT"; exit 1
  fi
else
  echo "::error::Add the GOOGLE_SERVICES_JSON secret (Settings > Secrets and variables > Actions; paste the whole google-services.json text from the Firebase console)."
  exit 1
fi
if ! python3 - "$OUT" <<'PY'
import json, sys
try:
    data = json.load(open(sys.argv[1], encoding="utf-8"))
except Exception:
    print("::error::google-services.json from the secret is not valid JSON. Paste the whole file text again into GOOGLE_SERVICES_JSON.")
    sys.exit(1)
names = [c.get("client_info", {}).get("android_client_info", {}).get("package_name") for c in data.get("client", [])]
if "com.arclife.app" not in names:
    print("::error::google-services.json has no Android app with package_name com.arclife.app. In the Firebase console add an Android app with that package and download the file again.")
    sys.exit(1)
PY
then
  rm -f "$OUT"; exit 1
fi
echo "google-services.json written and checked (contents not shown)."
