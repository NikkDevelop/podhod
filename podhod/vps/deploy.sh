#!/usr/bin/env bash
# Запускать из папки podhod: bash vps/deploy.sh "заметки к версии"
#
# Приватный ключ подписи обновлений (.update-signing-key.pem) остаётся на компьютере.
# На сервер уезжает только подписанный android-version.json.
set -euo pipefail
cd "$(dirname "$0")/.."

NOTES="${1:-Обновление приложения}"
VPS="${VPS:-vps}"
SSH="${SSH:-/c/Windows/System32/OpenSSH/ssh.exe}"
SCP="${SCP:-/c/Windows/System32/OpenSSH/scp.exe}"
OPENSSL="${OPENSSL:-openssl}"
[ -x "$SSH" ] || SSH=ssh
[ -x "$SCP" ] || SCP=scp
REMOTE="${REMOTE:-/opt/podhod}"
SIGN_KEY="${SIGN_KEY:-.update-signing-key.pem}"
PUBLIC_KEY="../podhod-android/app/src/main/res/raw/update_public.pem"

if [ ! -f "$SIGN_KEY" ]; then
  echo "нет ключа подписи обновлений: $SIGN_KEY" >&2
  echo "ключ хранится офлайн (см. docs/KEY-STORAGE.md), на сервер его не заливаем" >&2
  exit 1
fi
if [ ! -f "$PUBLIC_KEY" ]; then
  echo "нет публичного ключа обновлений: $PUBLIC_KEY" >&2
  exit 1
fi

( cd ../podhod-android && ./gradlew.bat assembleRelease -q )

cp ../podhod-android/app/build/outputs/apk/release/app-release.apk android/podhod.apk
SHA=$(sha256sum android/podhod.apk | awk '{print $1}')
SIZE=$(stat -c%s android/podhod.apk)
CODE=$(sed -n 's/.*versionCode = \([0-9][0-9]*\).*/\1/p' ../podhod-android/app/build.gradle.kts | head -1)
NAME=$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' ../podhod-android/app/build.gradle.kts | head -1)
DATE=$(date +%d.%m.%Y)

# Та же строка, что собирает UpdateClient.canonical().
CANON=$(mktemp)
{
  printf '%s\n' "$CODE"
  printf '%s\n' "$NAME"
  printf '%s\n' "/android/podhod.apk"
  printf '%s\n' "$SHA"
  printf '%s\n' "$SIZE"
  printf '%s\n' "$DATE"
  printf '%s' "26"
} > "$CANON"

SIG_BIN=$(mktemp)
"$OPENSSL" dgst -sha256 -sign "$SIGN_KEY" -out "$SIG_BIN" "$CANON"
"$OPENSSL" dgst -sha256 -verify "$PUBLIC_KEY" -signature "$SIG_BIN" "$CANON" > /dev/null
SIGNATURE=$(base64 -w0 < "$SIG_BIN")
rm -f "$CANON" "$SIG_BIN"

python - "$CODE" "$NAME" "$SHA" "$SIZE" "$NOTES" "$DATE" "$SIGNATURE" <<'PY'
import io, json, sys
code, name, sha, size, notes, date, signature = sys.argv[1:8]
data = {
  "versionCode": int(code),
  "versionName": name,
  "apk": "/android/podhod.apk",
  "sha256": sha,
  "size": int(size),
  "date": date,
  "notes": notes,
  "minSdk": 26,
  "signature": signature
}
io.open("android-version.json", "w", encoding="utf-8").write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
PY

"$SSH" "$VPS" "mkdir -p $REMOTE/android $REMOTE/vps $REMOTE/crashes $REMOTE/tls"
"$SCP" serve.js android-version.json "$VPS:$REMOTE/"
"$SCP" android/podhod.apk "$VPS:$REMOTE/android/podhod.apk"
"$SCP" vps/install.sh vps/podhod.service vps/device-tokens.js "$VPS:$REMOTE/vps/"
"$SCP" .tls/server.key .tls/server.crt .tls/server-chain.crt .tls/ca.crt "$VPS:$REMOTE/tls/"
if [ -f .env ]; then "$SCP" .env "$VPS:$REMOTE/.env"; fi
"$SCP" .coach-token "$VPS:$REMOTE/.coach-token"
# .device-tokens.json не заливаем: реестр живёт только на сервере.
"$SSH" "$VPS" "bash $REMOTE/vps/install.sh"
