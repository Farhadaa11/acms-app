#!/usr/bin/env bash
# Usage: ANDROID_HOME=... scripts/publish-android.sh signed.apk ssh-destination
# Use an SSH alias or agent for authentication. The server serves /downloads/android/
# from /var/www/ACMS/android and the website APK from front/public/downloads.
set -euo pipefail
apk=${1:?signed APK required}
host=${2:?SSH destination required}
tools=${ANDROID_BUILD_TOOLS:-${ANDROID_HOME:?}/build-tools/36.0.0}
cert=9a917f0904780b84adc764438a0bdd80bfe3ac433c93ecd29935568d3f5a9265
# Ask apksigner to check the JAR signature too. The actual minimum remains API 24.
signature=$("$tools/apksigner" verify --min-sdk-version 23 --verbose --print-certs "$apk")
for scheme in v1 v2 v3; do
  grep -Eq "^Verified using $scheme scheme .*: true$" <<<"$signature" ||
    { echo "Missing APK signing scheme $scheme" >&2; exit 1; }
done
"$tools/zipalign" -c -P 16 4 "$apk"
test "$(awk '/certificate SHA-256 digest:/ {print $NF}' <<<"$signature")" = "$cert"
info=$("$tools/aapt" dump badging "$apk")
code=$(sed -n "s/^package: name='com\\.aistudio\\.applet\\.kyluqn' versionCode='\\([0-9]*\\)'.*/\\1/p" <<<"$info")
[[ $code =~ ^[1-9][0-9]*$ ]]
# Keep the website and in-app download installable from the same standalone APK.
grep -qx "sdkVersion:'24'" <<<"$info" || { echo "Expected Android 7 minimum" >&2; exit 1; }
python3 - "$apk" <<'PYTHON'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as archive:
    libs = {}
    for name in archive.namelist():
        if name.startswith('lib/') and name.endswith('.so'):
            _, abi, lib = name.split('/')
            libs.setdefault(abi, set()).add(lib)
    required = {'arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64'}
    if not required.issubset(libs) or any(libs[a] != libs['arm64-v8a'] for a in required):
        sys.exit('Universal APK required with matching native libraries across all four ABIs')
    if not {'libonnxruntime.so', 'libonnxruntime4j_jni.so'}.issubset(libs['arm64-v8a']):
        sys.exit('Missing native face models runtime')
PYTHON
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
install -d -m755 android front/public/downloads/android front/public/downloads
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
# Publish the manifest through Next.js public/ for /downloads/android/latest.json.
cp android/.next.json front/public/downloads/android/.next.json
mv front/public/downloads/android/.next.json front/public/downloads/android/latest.json
mv android/.next.json android/latest.json
cat android/latest.json
REMOTE
