#!/usr/bin/env bash
# Supplemental only. No APK artifacts, no retries of instrumentation.
set -euo pipefail
mode="$1"
out=stage6-results
base=a809e66e50265060e85607218a3daee95addaf4c
apk=app/build/outputs/apk/debug/app-debug.apk
testapk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p "$out"
printf '%s\n' "$base" > "$out/source-base.txt"
printf '%s\n' "$(git rev-parse HEAD)" > "$out/diagnostic-head.txt"
sha256sum "$apk" "$testapk" > "$out/apk-sha256.txt"
adb wait-for-device
adb shell svc wifi disable
adb shell svc data disable
adb install -r "$apk"
adb install -r "$testapk"
failed=0
run_case() {
    local size="$1" font="$2" method="$3"
    local w=${size%x*} h=${size#*x} path="$out/$size-$font-$method"
    local rc=0 pull=0
    mkdir -p "$path/frames"
    adb shell am force-stop com.velaelina.cards.debug
    adb shell wm density 320
    adb shell wm size "$((2*w))x$((2*h))"
    adb shell settings put system font_scale "$font"
    sleep 2
    adb shell wm size > "$path/size.txt"
    adb shell wm density > "$path/density.txt"
    adb shell settings get system font_scale > "$path/font.txt"
    adb shell mkdir -p /data/local/tmp/vela-c00-diag
    adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
    export VELA_NATIVE_SESSION="$path/frame-session.json"
    python3 scripts/native_adb_session.py prepare "$VELA_NATIVE_SESSION"
    timeout --signal=TERM --kill-after=20s 8m adb shell am instrument -w -r \
      -e class "com.velaelina.cards.Stage6SupplementalUiTest#$method" \
      -e velaC00PixelDiagnostics true -e velaQaVoicePack true \
      com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner > "$path/instrumentation.txt" 2>&1 || rc=$?
    python3 scripts/collect_native_frames.py "$path/frames" > "$path/frame-pull.txt" 2>&1 || pull=$?
    printf '%s\n' "$rc" > "$path/instrument-exit.txt"
    printf '%s\n' "$pull" > "$path/frame-pull-exit.txt"
    cat "$path/instrumentation.txt" "$path/frame-pull.txt"
    if [[ "$rc" != 0 || "$pull" != 0 ]] || ! grep -F 'OK (1 test)' "$path/instrumentation.txt" || grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$path/instrumentation.txt"; then
        failed=1
    fi
    if ! python3 - "$path" "$size" "$font" "$method" <<'PY'
import sys,json,hashlib,struct
from pathlib import Path
p,size,font,method=sys.argv[1:]; p=Path(p); w,h=map(int,size.split('x'))
ls=['es','en','fr','ru']
states={
'terminalStates':['win','loss'],
'maximumHomeAndFutureGuard':['max-locked','max-gold','missing-id-locked'],
'extremeFont':['stress-home','stress-settings','stress-top','stress-side','stress-courses','stress-m04','stress-m05','stress-m06','stress-m06-stop','stress-m06-replay','stress-m07']
}[method]
expected={f's6-{l}-{s}' for l in ls for s in states}
f=p/'frames'; png={x.stem for x in f.glob('*.png')}; js={x.stem for x in f.glob('*.json')}
assert png==js==expected, f'Incomplete capture evidence: missing {expected-png} extra {png-expected}'
for n in sorted(expected):
 b=(f/(n+'.png')).read_bytes(); j=json.loads((f/(n+'.json')).read_text())
 assert b[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack('>II',b[16:24])==(2*w,2*h), n
 assert j['name']==n and hashlib.sha256(b).hexdigest()==j['sha256'], n
 assert j['densityDpi']==320 and abs(j['fontScale']-float(font))<.01,n
print(f'{len(expected)} exact native captures verified for {size}/{font}/{method}')
PY
    then failed=1; fi
}
case "$mode" in
  1.0|1.3)
    for sz in 320x640 360x640 393x852 412x915 430x932; do
      # Existing CI96 primary captures and full journeys are not repeated.
      run_case "$sz" "$mode" terminalStates
    done
    if [[ "$mode" == 1.3 ]]; then
      run_case 320x640 "$mode" maximumHomeAndFutureGuard
      run_case 430x932 "$mode" maximumHomeAndFutureGuard
    fi
    ;;
  terminal-320-1.0) run_case 320x640 1.0 terminalStates ;;
  320x640|430x932) run_case "$mode" 2.0 extremeFont ;;
  *) exit 2 ;;
esac
sha256sum -c "$out/apk-sha256.txt"
exit "$failed"
