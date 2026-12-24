#!/usr/bin/env bash
# QA-only: one clean emulator per profile, bounded execution, per-test diagnostics.
set -euo pipefail
profile="$1"
signing_status="$2"
case "$profile" in default|compact) ;; *) echo "Invalid profile: $profile"; exit 2;; esac
out="qa-reports/$profile"
mkdir -p "$out"
# Capture starts/finishes even when instrumentation stops responding.
adb logcat -c
adb logcat -v threadtime TestRunner:I AndroidRuntime:E VelaAudio:V '*:S' > "$out/test-logcat.txt" 2>&1 &
log_pid=$!
finish() {
    rc=$?
    trap - EXIT
    kill "$log_pid" 2>/dev/null || true
    wait "$log_pid" 2>/dev/null || true
    if [[ -d app/build/reports/androidTests/connected ]]; then
        cp -r app/build/reports/androidTests/connected/. "$out/"
    fi
    if [[ -d app/build/outputs/androidTest-results/connected ]]; then
        mkdir -p "$out/xml"
        cp -r app/build/outputs/androidTest-results/connected/. "$out/xml/"
    fi
    echo "$profile Android tests exit=$rc"
    tail -n 100 "$out/test-logcat.txt" || true
    if [[ "$rc" != 0 ]]; then
        timeout 20s adb shell dumpsys activity instrumentation > "$out/instrumentation.txt" 2>&1 || true
        timeout 20s adb logcat -d -t 1500 > "$out/logcat-tail.txt" 2>&1 || true
    fi
    exit "$rc"
}
trap finish EXIT
# The emulator runner may return before Android's services are published (CI #68).
# Wait for the boot flag and both services, with a bounded, fail-closed deadline.
ready=0
for attempt in $(seq 1 30); do
    if [[ "$(timeout 5s adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] &&
       timeout 5s adb shell service check phone | grep -q 'Service phone: found' &&
       timeout 5s adb shell service check wifi | grep -q 'Service wifi: found'; then
        ready=1
        break
    fi
    sleep 2
done
if [[ "$ready" != 1 ]]; then
    echo "Android boot/phone/wifi services not ready; offline test cannot start" >&2
    exit 20
fi
timeout 15s adb shell svc wifi disable
timeout 15s adb shell svc data disable
if [[ "$profile" == default ]]; then
    if [[ "$signing_status" == compatible ]]; then
        adb install baseline/app-debug.apk
        adb shell am start -n com.velaelina.cards.debug/com.velaelina.cards.MainActivity
        adb shell am force-stop com.velaelina.cards.debug
        adb shell run-as com.velaelina.cards.debug mkdir -p shared_prefs
        adb shell "run-as com.velaelina.cards.debug sh -c 'cat > shared_prefs/vela_progress.xml'" < scripts/update_fixture.xml
        adb install -r app/build/outputs/apk/debug/app-debug.apk
        adb shell run-as com.velaelina.cards.debug cat shared_prefs/vela_progress.xml | grep 'parts.proa'
        echo 'Emulator in-place installation preserved fixture file' >> update-compatibility.txt
        adb shell pm clear com.velaelina.cards.debug
    else
        echo 'B01 blocked: prior certificate unavailable or incompatible; no destructive reinstall for user' >> update-compatibility.txt
    fi
else
    adb shell wm size 720x1280
    adb shell wm density 320
    adb shell settings put system font_scale 1.3
    # Reconfigure before any application/test process starts on this emulator.
    adb shell wm size
    adb shell wm density
    adb shell settings get system font_scale
fi
# Prevent a stalled instrumentation run from consuming the entire workflow.
# Each profile must return success; no retry or ignored failure.
rm -rf app/build/reports/androidTests/connected app/build/outputs/androidTest-results/connected
profile_timeout=8m
# Recovery adds the full C01-C05 suite and real-clock M04 traces to CI75.
# Retain a bounded failure deadline; allow the larger mandatory suite to finish.
if [[ "${GITHUB_REF:-}" == "refs/heads/recovery/version-c-from-b" ]]; then profile_timeout=30m; fi
timeout --signal=TERM --kill-after=20s "$profile_timeout" gradle --no-daemon :app:connectedDebugAndroidTest --rerun
