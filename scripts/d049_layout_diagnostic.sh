#!/usr/bin/env bash
# Diagnostic only: run independent size profiles even when an earlier profile fails.
# This is not a D1 gate. All failed or missing profiles produce a failing exit.
set -euo pipefail
out=qa-reports/diagnostic
font="$DIAGNOSTIC_PROFILE"
[[ "$font" == 1.0 || "$font" == 1.3 ]]
adb wait-for-device
adb shell svc wifi disable
adb shell svc data disable
apk=app/build/outputs/apk/debug/app-debug.apk
sha256sum "$apk" > "$out/apk-sha256.txt"
adb install -r "$apk"
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
failed=0
for size in 320x640 360x640 393x852 412x915 430x932; do
  w=${size%x*}; h=${size#*x}
  path="$out/$size-$font"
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
  rc=0
  timeout --signal=TERM --kill-after=20s 8m adb shell am instrument -w -r \
    -e class com.velaelina.cards.ReleaseFixLayoutUiTest#primaryMatrix \
    -e velaC00PixelDiagnostics true -e velaQaVoicePack true \
    com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner > "$path/instrumentation.txt" 2>&1 || rc=$?
  printf '%s\n' "$rc" > "$path/exit.txt"
  pull=0
  timeout 45s adb pull /data/local/tmp/vela-c00-diag/. "$path/frames/" > "$path/pull.txt" 2>&1 || pull=$?
  adb logcat -d -v threadtime VelaD049Layout:V TestRunner:I '*:S' > "$path/logcat.txt"
  echo "=== $size / font $font ==="
  cat "$path/instrumentation.txt"
  grep VelaD049Layout "$path/logcat.txt" || true
  if [[ "$rc" != 0 || "$pull" != 0 ]] || ! grep -Fq 'OK (1 test)' "$path/instrumentation.txt" || grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$path/instrumentation.txt"; then
    echo "$size-$font FAIL"
    failed=1
  else
    python3 - "$path/frames" <<'PY' || failed=1
from pathlib import Path
import json, hashlib, sys
root=Path(sys.argv[1])
expected={f'rf-{lang}-{screen}' for lang in ('es','en','fr','ru') for screen in ('home','home-regata','settings','catalogue','m01','m02','m03','m04','m05','m06','m06-stop','m06-replay','m07')}
actual={p.stem for p in root.glob('*.png')}
assert expected <= actual, sorted(expected-actual)
for key in expected:
    payload=(root/(key+'.png')).read_bytes()
    meta=json.loads((root/(key+'.json')).read_text())
    assert hashlib.sha256(payload).hexdigest()==meta['sha256'],key
print('52 exact native captures verified.')
PY
  fi
done
sha256sum -c "$out/apk-sha256.txt"
exit "$failed"
