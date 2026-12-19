#!/usr/bin/env bash
# Capture CI75 production source in a separate native emulator. Only test
# source is added to the worktree; no diagnostic tags in the original UI.
set -euo pipefail
profile="$1"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="$(pwd)/qa-reports/$profile/baseline-visual"
base=9147d0a662ac00e6d6b94d7843d54d625fbcd66d
work="$(pwd)/.baseline-native-worktree"
mkdir -p "$out"
test "$(git -C "$work" rev-parse HEAD)" = "$base"
git -C "$work" diff --exit-code "$base" -- app/src/main app/build.gradle.kts
ready=0
for i in $(seq 1 30); do
    if [[ "$(timeout 5s adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then ready=1; break; fi
    sleep 2
done
test "$ready" = 1
adb shell svc wifi disable
adb shell svc data disable
if [[ "$profile" == compact ]]; then
    adb shell wm size 720x1280
    adb shell wm density 320
    adb shell settings put system font_scale 1.3
fi
adb install "$work/app/build/outputs/apk/debug/app-debug.apk"
adb install "$work/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
rc=0
timeout 240s adb shell am instrument -w -r -e class com.velaelina.cards.C03BaselineNativeAudit com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "$out/instrumentation.txt" || rc=$?
for id in 01 02 03 04 05 06 07 08; do
    for side in l r; do
        adb exec-out run-as com.velaelina.cards.debug cat "files/baseline-m05-$id-$side.png" > "$out/baseline-m05-$id-$side.png"
        test -s "$out/baseline-m05-$id-$side.png"
    done
done
adb exec-out run-as com.velaelina.cards.debug cat files/baseline-m05-audit.csv > "$out/audit.csv"

printf '%s\n' "$base" > "$out/base-sha.txt"
printf '%s\n' "$GITHUB_SHA" > "$out/candidate-sha.txt"
sha256sum "$work/app/build/outputs/apk/debug/app-debug.apk" > "$out/base-apk-sha256.txt"
(cd "$out"; sha256sum baseline-m05-*.png audit.csv > SHA256SUMS.txt)
test "$rc" = 0
grep -F 'OK (1 test)' "$out/instrumentation.txt"
if grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$out/instrumentation.txt"; then exit 1; fi
test "$(wc -l < "$out/audit.csv")" = 17
