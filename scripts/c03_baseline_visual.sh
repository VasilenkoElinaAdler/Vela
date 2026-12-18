#!/usr/bin/env bash
set -euo pipefail
profile="$1"
out="$(pwd)/qa-reports/$profile/baseline-visual"
mkdir -p "$out"
base=9147d0a662ac00e6d6b94d7843d54d625fbcd66d
work=$(mktemp -d)
trap 'git worktree remove --force "$work" >/dev/null 2>&1 || true' EXIT
git worktree add --detach "$work" "$base"
test "$(git -C "$work" rev-parse HEAD)" = "$base"
cp scripts/C03BaselineNativeAudit.kt "$work/app/src/androidTest/java/com/velaelina/cards/"
# Only test source added to frozen baseline; production tree remains identical.
git -C "$work" diff --exit-code "$base" -- app/src/main app/build.gradle.kts
adb uninstall com.velaelina.cards.debug.test || true
adb uninstall com.velaelina.cards.debug || true
(cd "$work"; timeout 6m gradle --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest)
adb install "$work/app/build/outputs/apk/debug/app-debug.apk"
adb install "$work/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
timeout 120s adb shell am instrument -w -r -e class com.velaelina.cards.C03BaselineNativeAudit com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "$out/instrumentation.txt"
grep -F 'OK (1 test)' "$out/instrumentation.txt"
for id in 01 02 03 04 05 06 07 08; do
  adb exec-out run-as com.velaelina.cards.debug cat "files/baseline-m05-$id.png" > "$out/baseline-m05-$id.png"
done
printf '%s\n' "$base" > "$out/base-sha.txt"
(cd "$out"; sha256sum baseline-m05-*.png > SHA256SUMS.txt)
