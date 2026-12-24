#!/usr/bin/env bash
# D048 targeted native lifecycle check. Run only on a fresh CI emulator.
set -euo pipefail
profile="$1"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="qa-reports/$profile/process-death"
mkdir -p "$out"
pkg=com.velaelina.cards.debug
testpkg="$pkg.test/androidx.test.runner.AndroidJUnitRunner"
ready=0
for i in $(seq 1 30); do
    if [[ "$(timeout 5s adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]] &&
       timeout 5s adb shell service check phone | grep -q 'Service phone: found' &&
       timeout 5s adb shell service check wifi | grep -q 'Service wifi: found'; then ready=1; break; fi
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
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
pid=""
trap 'if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; fi' EXIT
for mission in m04 m06; do
    case "$mission" in
      m04) klass=M04DemoLifecycleTest;;
      m06) klass=M06LessonTest;;
    esac
    file="$mission-death-oracle.txt"
    for state in pending complete; do
        adb shell am force-stop "$pkg"
        adb shell pm clear "$pkg" | grep -Fx Success
        seed="$out/$mission-$state-seed.txt"
        restore="$out/$mission-$state-restore.txt"
        oracle="$out/$mission-$state-oracle.txt"
        trace="$out/$mission-$state-pids.txt"
        timeout 120s adb shell am instrument -w -r -e class "com.velaelina.cards.$klass#processDeathPersistence" -e velaDeathPhase "seed-$state" "$testpkg" > "$seed" 2>&1 &
        pid=$!
        found=""
        for i in $(seq 1 60); do
            kill -0 "$pid" || { cat "$seed"; exit 1; }
            if adb exec-out run-as "$pkg" cat "files/$file" > "$oracle" 2>/dev/null; then
                found=$(head -n1 "$oracle" | tr -d '\r')
                if [[ "$found" =~ ^[0-9]+$ ]] && [[ "$(wc -l < "$oracle")" -ge 8 ]] &&
                   [[ "$(adb shell pidof "$pkg" | tr -d '\r')" == "$found" ]]; then break; fi
            fi
            found=""
            sleep 1
        done
        test -n "$found"
        printf 'live_pid=%s\n' "$found" > "$trace"
        # Deliberately kill while the test is blocked, before Activity/JUnit teardown.
        adb shell am force-stop "$pkg"
        if adb shell pidof "$pkg" | grep -q '[0-9]'; then echo 'Process survived force-stop'; exit 1; fi
        printf 'absent_after_force_stop=yes\n' >> "$trace"
        seed_rc=0
        wait "$pid" || seed_rc=$?
        pid=""
        printf 'seed_exit=%s\n' "$seed_rc" >> "$trace"
        if grep -F 'OK (1 test)' "$seed"; then echo 'Seed returned normally'; exit 1; fi
        if grep -F 'Host did not kill living' "$seed"; then exit 1; fi
        if [[ "$seed_rc" == 124 || "$seed_rc" == 137 ]]; then exit 1; fi
        timeout 120s adb shell am instrument -w -r -e class "com.velaelina.cards.$klass#processDeathPersistence" -e velaDeathPhase "restore-$state" "$testpkg" | tee "$restore"
        grep -F 'OK (1 test)' "$restore"
        if grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$restore"; then exit 1; fi
        printf 'restore_pass=yes\n' >> "$trace"
    done
done
printf '%s\n' "$GITHUB_SHA" > "$out/candidate-sha.txt"
sha256sum app/build/outputs/apk/debug/app-debug.apk > "$out/apk-sha256.txt"
