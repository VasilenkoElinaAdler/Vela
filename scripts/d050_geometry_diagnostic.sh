#!/usr/bin/env bash
# Decision 049: exact debug APK, ten complete four-locale native visual profiles.
set -euo pipefail
out=d050-results
mkdir -p "$out"
sha256sum app/build/outputs/apk/debug/app-debug.apk > apk-sha256.txt
adb wait-for-device
adb shell svc wifi disable
adb shell svc data disable
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
sha256sum app/build/outputs/apk/debug/app-debug.apk > apk-sha256.txt
for size in "$1"; do
  for font in 2.0; do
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
    cp apk-sha256.txt "$path/apk-sha256.txt"
    adb shell mkdir -p /data/local/tmp/vela-c00-diag
    adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
    export VELA_NATIVE_SESSION="$path/frame-session.json"
    python3 scripts/native_adb_session.py prepare "$VELA_NATIVE_SESSION"
    rc=0
    timeout --signal=TERM --kill-after=20s 8m adb shell am instrument -w -r \
      -e class com.velaelina.cards.ReleaseFixLayoutUiTest#primaryMatrix \
      -e velaC00PixelDiagnostics true -e velaQaVoicePack true \
      com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner > "$path/instrumentation.txt" 2>&1 || rc=$?
    # Retain exact instrumentation result; only evidence transfer may retry.
    pull=0
    python3 scripts/collect_native_frames.py "$path/frames" > "$path/frame-pull.txt" 2>&1 || pull=$?
    cat "$path/frame-pull.txt"
    printf '%s\n' "$pull" > "$path/frame-pull-exit.txt"
    cat "$path/instrumentation.txt"
    test "$rc" = 0
    test "$pull" = 0
    grep -F 'OK (1 test)' "$path/instrumentation.txt"
    ! grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$path/instrumentation.txt"
  done
done
sha256sum -c apk-sha256.txt
python3 - "$1" <<'PYCODE'
import json,hashlib,struct,sys
from pathlib import Path
size=sys.argv[1]; w,h=map(int,size.split("x"))
p=Path("d050-results")/(size+"-2.0")
frames=p/"frames"
states=("home","home-regata","settings","catalogue","m01","m02","m03","m04","m05","m06","m06-stop","m06-replay","m07")
expected={f"rf-{lang}-{state}" for lang in ("es","en","fr","ru") for state in states}
assert {x.stem for x in frames.glob("rf-*.png")}==expected
assert {x.stem for x in frames.glob("rf-*.json")}==expected
for name in expected:
 b=(frames/(name+".png")).read_bytes(); m=json.loads((frames/(name+".json")).read_text())
 assert b[:8]==b"\x89PNG\r\n\x1a\n" and struct.unpack(">II",b[16:24])==(2*w,2*h)
 assert m["name"]==name and m["sha256"]==hashlib.sha256(b).hexdigest()
 assert m["densityDpi"]==320 and abs(m["fontScale"]-2.0)<.01, name
print("52 exact native captures verified at actual system fontScale 2.0")
PYCODE
