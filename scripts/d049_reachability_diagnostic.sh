#!/usr/bin/env bash
# Independent native full-journey diagnostic. No QA APK delivery.
set -euo pipefail
out=qa-reports/diagnostic
font="$DIAGNOSTIC_PROFILE"
size="$DIAGNOSTIC_SIZE"
[[ "$font" == 1.3 && ( "$size" == 320x640 || "$size" == 360x640 ) ]]
adb wait-for-device
adb shell svc wifi disable
adb shell svc data disable
apk=app/build/outputs/apk/debug/app-debug.apk
sha256sum "$apk" > "$out/apk-sha256.txt"
adb install -r "$apk"
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
w=${size%x*}; h=${size#*x}
path="$out/reach-$size-$font"
mkdir -p "$path/frames"
adb shell am force-stop com.velaelina.cards.debug
adb shell wm density 320
adb shell wm size "$((2*w))x$((2*h))"
adb shell settings put system font_scale "$font"
sleep 2
adb shell wm size > "$path/size.txt"
adb shell wm density > "$path/density.txt"
adb shell settings get system font_scale > "$path/font.txt"
printf '%s\n' "$GITHUB_SHA" > "$path/candidate-sha.txt"
adb shell mkdir -p /data/local/tmp/vela-c00-diag
adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
adb logcat -c
adb logcat -v threadtime VelaD049Reachability:I VelaD049M07:I VelaD049Terminal:I TestRunner:I '*:S' > "$path/logcat.txt" &
logpid=$!
trap 'kill "$logpid" 2>/dev/null || true' EXIT
rc=0
timeout --signal=TERM --kill-after=20s 18m adb shell am instrument -w -r \
  -e class com.velaelina.cards.ReleaseFixJourneyUiTest \
  -e velaD049Reachability true -e velaC00PixelDiagnostics true -e velaQaVoicePack true \
  com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner > "$path/instrumentation.txt" 2>&1 || rc=$?
printf '%s\n' "$rc" > "$path/exit.txt"
pull=0
timeout 60s adb pull /data/local/tmp/vela-c00-diag/. "$path/frames/" > "$path/pull.txt" 2>&1 || pull=$?
kill "$logpid" 2>/dev/null || true
wait "$logpid" 2>/dev/null || true
trap - EXIT
echo "=== reachability $size / font $font ==="
cat "$path/instrumentation.txt"
grep -E 'VelaD049Reachability|verifiedUnique=' "$path/logcat.txt" || true
[[ "$rc" == 0 && "$pull" == 0 ]]
grep -Fq 'OK (4 tests)' "$path/instrumentation.txt"
if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$path/instrumentation.txt"; then exit 1; fi
for lang in es en fr ru; do
  grep -Fq "locale=$lang verifiedUnique=43 total=43" "$path/logcat.txt"
  for mission in top side courses m04 m05; do
    grep -Fq "locale=$lang mission=$mission " "$path/logcat.txt"
  done
done
python3 - "$path/frames" <<'PY'
from pathlib import Path
import json, hashlib, sys
root=Path(sys.argv[1])
expected={f'rf-{lang}-result-{key}' for lang in ('es','en','fr','ru') for key in ('top','side','courses','m04','m05','m06','m07')}
expected |= {f'rf-{lang}-reach-{key}' for lang in ('es','en','fr','ru') for key in ('top','side','courses','m04','m05')}
actual={p.stem for p in root.glob('*.png')}
assert expected <= actual, sorted(expected-actual)
for key in expected:
    payload=(root/(key+'.png')).read_bytes()
    meta=json.loads((root/(key+'.json')).read_text())
    assert hashlib.sha256(payload).hexdigest()==meta['sha256'],key
print('48 native captures and 172 unique task completions per profile verified.')
PY
sha256sum -c "$out/apk-sha256.txt"
