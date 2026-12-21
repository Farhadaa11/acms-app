#!/usr/bin/env bash
# Usage: ANDROID_HOME=... scripts/publish-android.sh signed.apk ssh-destination
# Use an SSH alias or agent for authentication. The server serves /downloads/android/
# from /var/www/ACMS/android and the website APK from front/public/downloads.
set -euo pipefail
apk=${1:?signed APK required}
host=${2:?SSH destination required}
tools=${ANDROID_BUILD_TOOLS:-${ANDROID_HOME:?}/build-tools/36.0.0}
cert=9a917f0904780b84adc764438a0bdd80bfe3ac433c93ecd29935568d3f5a9265
signature=$("$tools/apksigner" verify --print-certs "$apk")
test "$(awk '/certificate SHA-256 digest:/ {print $NF}' <<<"$signature")" = "$cert"
info=$("$tools/aapt" dump badging "$apk")
code=$(sed -n "s/^package: name='com\\.aistudio\\.applet\\.kyluqn' versionCode='\\([0-9]*\\)'.*/\\1/p" <<<"$info")
[[ $code =~ ^[1-9][0-9]*$ ]]
hash=$(sha256sum "$apk" | cut -d' ' -f1)
size=$(stat -c %s "$apk")
(( size > 0 && size <= 250000000 ))
sshargs=(-o BatchMode=yes)
if [[ -n ${DEPLOY_KEY:-} ]]; then sshargs+=(-i "$DEPLOY_KEY"); fi
remote=$(ssh "${sshargs[@]}" "$host" 'mktemp /var/www/ACMS/.release.XXXXXXXX')
[[ $remote =~ ^/var/www/ACMS/\.release\.[a-zA-Z0-9]+$ ]]
scp "${sshargs[@]}" "$apk" "$host:$remote"
ssh "${sshargs[@]}" "$host" bash -s -- "$remote" "$code" "$size" "$hash" <<'REMOTE'
set -euo pipefail
cd /var/www/ACMS
trap 'rm -f "$1"' EXIT
echo "$4  $1" | sha256sum -c -
install -d -m755 android
exec 9>.android-release-lock
flock -x 9
if test -f android/latest.json; then
  old=$(python3 -c 'import json;print(json.load(open("android/latest.json"))["versionCode"])')
  (( $2 > old )) || { echo "Increase versionCode before publishing"; exit 1; }
fi
target=front/public/downloads/ACMS-Citizen.apk
if test -f "$target"; then
  cp -p "$target" "/var/backups/acms-before-$2-$(date +%s).apk"
fi
chmod 644 "$1"
mv "$1" "android/citizen-$2.apk"
printf '{"versionCode":%s,"size":%s,"sha256":"%s"}\n' "$2" "$3" "$4" > android/.next.json
chmod 644 android/.next.json
cp "android/citizen-$2.apk" .website-apk
mv .website-apk "$target"
mv android/.next.json android/latest.json
cat android/latest.json
REMOTE
