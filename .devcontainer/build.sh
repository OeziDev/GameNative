#!/usr/bin/env bash
# Builds OeziPlay in a GitHub codespace, for the days on which GitHub Actions hands out no machines.
# Publishes the unsigned bundle as the release oezi-NUMBER, like .github/workflows/oeziplay.yml does.
# The state and the log go to the branch oeziplay-codespace-out.
set -uo pipefail
NUMBER=32
REPO=OeziDev/GameNative
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT=/tmp/oezi-out
LOG=$OUT/log.txt
API=https://api.github.com/repos/$REPO
mkdir -p "$OUT"
cd "$ROOT" || exit 1

say() {
  echo "== $1"
  echo "$(date -u '+%H:%M:%S') $1" >> "$OUT/state.txt"
  local d
  d=$(mktemp -d)
  cp "$OUT/state.txt" "$d/"
  if [ -f "$LOG" ]; then tail -c 400000 "$LOG" > "$d/log.txt"; fi
  if [ -d "$OUT/tests" ]; then cp -r "$OUT/tests" "$d/"; fi
  (
    cd "$d" && git init -q && git add -A &&
      git -c user.name=OeziDev -c user.email=oezidev@users.noreply.github.com commit -q -m "$1" &&
      git push -q -f "https://x-access-token:${GITHUB_TOKEN:-}@github.com/$REPO" HEAD:refs/heads/oeziplay-codespace-out
  ) > /dev/null 2>&1 || echo "(the state could not be sent)"
  rm -rf "$d"
}

fail() {
  say "FAILED: $1"
  tail -n 40 "$LOG"
  echo
  echo "OLMADI: $1. Bu ekranin resmini Claude'a at."
  exit 1
}

run() {
  echo "\$ $*" >> "$LOG"
  "$@" 2>&1 | tee -a "$LOG"
  return "${PIPESTATUS[0]}"
}

say "started on $(nproc) cores, $(free -g | awk '/^Mem/{print $2}') GB, $(df -BG --output=avail / | tail -1 | tr -d ' ') free"

export JAVA_HOME=${JAVA_HOME:-/usr/local/sdkman/candidates/java/current}
export ANDROID_HOME=$HOME/android-sdk
export ANDROID_SDK_ROOT=$ANDROID_HOME
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH
run java -version || fail "no Java"

if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  for v in 13114758 11076708; do
    curl -fsSL -o /tmp/tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-${v}_latest.zip" && break
  done
  run unzip -q -o /tmp/tools.zip -d /tmp/tools || fail "the Android tools did not arrive"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv /tmp/tools/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest"
fi
(yes || true) 2> /dev/null | sdkmanager --licenses > /dev/null 2>&1
run sdkmanager --install "platform-tools" "platforms;android-36" "ndk;27.3.13750724" "cmake;3.22.1" > /dev/null || fail "Android SDK"
say "Android SDK is ready"

run git submodule update --init --recursive iq80-leveldb/upstream snappy-java/upstream || fail "submodules"
printf 'POSTHOG_API_KEY=%s\nPOSTHOG_HOST=%s\n' "$POSTHOG_API_KEY" "$POSTHOG_HOST" > local.properties

# No swap here, so the two memory-hungry halves run one after the other
G=(./gradlew --no-configuration-cache --max-workers=4 "-Dorg.gradle.jvmargs=-Xmx7g -Dfile.encoding=UTF-8" "-POEZI_BUILD=$NUMBER")
run "${G[@]}" :app:compileLegacyReleaseKotlin || fail "compiling"
say "compiled"
./gradlew --stop > /dev/null 2>&1
pkill -f KotlinCompileDaemon
run "${G[@]}" :app:bundleLegacyRelease || fail "bundling"
./gradlew --stop > /dev/null 2>&1
AAB=app/build/outputs/bundle/legacyRelease/app-legacy-release.aab
[ -s "$AAB" ] || fail "no bundle"
say "built, $(du -m "$AAB" | cut -f1) MB"

auth=(-H "Authorization: Bearer ${GITHUB_TOKEN:-}" -H "Accept: application/vnd.github+json")
body=$(printf '{"tag_name":"oezi-%s","target_commitish":"%s","name":"OeziPlay %s","body":"Personal build based on GameNative (GPL-3.0), not affiliated with the GameNative project. Source: this branch."}' \
  "$NUMBER" "$(git rev-parse HEAD)" "$NUMBER")
id=$(curl -fsS "${auth[@]}" -d "$body" "$API/releases" 2>> "$LOG" | grep -m1 -o '"id": *[0-9]*' | grep -o '[0-9]*')
[ -n "$id" ] || fail "the release could not be made"
curl -fsS "${auth[@]}" -H "Content-Type: application/octet-stream" --data-binary "@$AAB" -o /dev/null \
  "https://uploads.github.com/repos/$REPO/releases/$id/assets?name=OeziPlay.aab" 2>> "$LOG" || fail "uploading"
say "PUBLISHED oezi-$NUMBER"
echo
echo "TAMAM KANKA, APK'nin ham hali hazir. Claude'a yaz, imzalayip gondersin."
echo "Testler arkadan devam ediyor, onlari beklemene gerek yok."

pkill -f KotlinCompileDaemon
run "${G[@]}" :app:testModernDebugUnitTest --tests 'app.gamenative.ui.oezi.*' --continue
code=$?
mkdir -p "$OUT/tests"
cp app/build/test-results/testModernDebugUnitTest/TEST-*.xml "$OUT/tests/" 2> /dev/null
cp app/build/oezi-screens/*.png "$OUT/tests/" 2> /dev/null
say "tests ended with $code"
