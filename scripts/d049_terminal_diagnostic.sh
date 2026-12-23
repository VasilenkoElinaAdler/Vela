#!/usr/bin/env bash
set -euo pipefail
out=qa-reports/diagnostic
ready=0
for attempt in $(seq 1 30); do
  if [[ "$(timeout 5s adb shell getprop sys.boot_completed | tr -d "\r")" == 1 ]] &&
     timeout 5s adb shell service check phone | grep -q "Service phone: found" &&
     timeout 5s adb shell service check wifi | grep -q "Service wifi: found"; then ready=1; break; fi
  sleep 2
done
test "$ready" = 1
timeout 15s adb shell svc wifi disable
timeout 15s adb shell svc data disable
if [[ "$DIAGNOSTIC_PROFILE" == compact ]]; then
  adb shell wm size 720x1280
  adb shell wm density 320
  adb shell settings put system font_scale 1.3
fi
{ adb shell wm size; adb shell wm density; adb shell settings get system font_scale; } | tee "$out/profile.txt"
adb shell mkdir -p /data/local/tmp/vela-c00-diag
adb logcat -c
adb logcat -v threadtime VelaD049Terminal:I VelaD049M07:V VelaAudio:V TestRunner:I AndroidRuntime:E "*:S" > "$out/test-logcat.txt" 2>&1 &
log_pid=$!
trap "kill $log_pid 2>/dev/null || true" EXIT
rc=0
timeout --signal=TERM --kill-after=20s 10m gradle --no-daemon :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.velaelina.cards.ReleaseFixJourneyUiTest -Pandroid.testInstrumentationRunnerArguments.velaC00PixelDiagnostics=true || rc=$?
printf "%s\n" "$rc" > "$out/test-exit.txt"
if [[ -d app/build/outputs/androidTest-results/connected ]]; then
  cp -r app/build/outputs/androidTest-results/connected "$out/xml"
fi
mkdir -p "$out/native"
pull=0
timeout 30s adb pull /data/local/tmp/vela-c00-diag/. "$out/native/" > "$out/pull.txt" 2>&1 || pull=$?
printf "%s\n" "$pull" > "$out/pull-exit.txt"
grep -E "VelaD049Terminal|VelaD049M07" "$out/test-logcat.txt" || true
if [[ "$rc" != 0 ]]; then exit "$rc"; fi
test "$pull" = 0
