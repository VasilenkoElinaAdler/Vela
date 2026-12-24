#!/usr/bin/env bash
# Decisions 049/050: ten retained profiles plus two actual 2.0 stress profiles.
set -euo pipefail
out=qa-reports/release-fix-matrix
mkdir -p "$out"
sha256sum -c apk-sha256.txt
adb wait-for-device
adb shell svc wifi disable
adb shell svc data disable
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
for size in 320x640 360x640 393x852 412x915 430x932; do
  fonts=(1.0 1.3)
  if [[ "$size" == 320x640 || "$size" == 430x932 ]]; then fonts+=(2.0); fi
  for font in "${fonts[@]}"; do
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
python3 scripts/release_fix_matrix_gate.py
