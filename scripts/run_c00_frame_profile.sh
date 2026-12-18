#!/usr/bin/env bash
# VE-C-00 rev5: original complete profile run, with test-only capture enabled.
# Preserve the original invocation, deadlines, profile settings, and exit status.
set -euo pipefail
profile="$1"
signing_status="$2"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="qa-reports/$profile"
mkdir -p "$out/frame-evidence"
shim=$(mktemp -d)
trap 'rm -rf "$shim"' EXIT
export C00_REAL_GRADLE
C00_REAL_GRADLE=$(command -v gradle)
test -x "$C00_REAL_GRADLE"
# The unchanged runner uses timeout ... gradle. An exec shim adds ONLY the
# diagnostic instrumentation argument after its existing boot/offline checks.
cat > "$shim/gradle" <<'SHIM'
#!/usr/bin/env bash
set -euo pipefail
timeout 15s adb shell mkdir -p /data/local/tmp/vela-c00-diag
timeout 15s adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
exec "$C00_REAL_GRADLE" "$@" -Pandroid.testInstrumentationRunnerArguments.velaC00PixelDiagnostics=true
SHIM
chmod 700 "$shim/gradle"
rc=0
PATH="$shim:$PATH" bash scripts/run_qa_android_profile.sh "$profile" "$signing_status" || rc=$?
printf '%s\n' "$rc" > "$out/frame-original-exit.txt"
# Pull before the emulator is shut down, even for an original failing run.
pull=0
timeout 30s adb pull /data/local/tmp/vela-c00-diag/. "$out/frame-evidence/" > "$out/frame-pull.txt" 2>&1 || pull=$?
echo "$pull" > "$out/frame-pull-exit.txt"
timeout 20s adb logcat -d -v threadtime VelaC00Frame:I VelaC00Diag:V '*:S' > "$out/frame-logcat.txt" 2>&1 || true
evidence=0
python3 - "$out/frame-evidence" <<'PY' || evidence=$?
from pathlib import Path
import sys
sys.path.insert(0,"scripts")
import recovery_test_evidence as vc
print("Verified exact native captures:",vc.verify_frame_evidence(Path(sys.argv[1])))
PY
printf '%s\n' "$evidence" > "$out/frame-evidence-exit.txt"
# Never convert an original FAIL into PASS; missing evidence also fails closed.
if [[ "$rc" != 0 ]]; then exit "$rc"; fi
if [[ "$pull" != 0 || "$evidence" != 0 ]]; then exit 1; fi

# Separate instrumentation invocations with an actual OS force-stop between them.
for state in pending complete; do
    for phase in seed restore; do
        if [[ "$phase" == restore ]]; then
            timeout 15s adb shell am force-stop com.velaelina.cards.debug
            if adb shell pidof com.velaelina.cards.debug | grep -q '[0-9]'; then exit 1; fi
        fi
        log="$out/process-death-$phase-$state.txt"
        timeout 90s adb shell am instrument -w -r -e class 'com.velaelina.cards.M04DemoLifecycleTest#processDeathPersistence' -e velaDeathPhase "$phase-$state" com.velaelina.cards.debug.test/androidx.test.runner.AndroidJUnitRunner | tee "$log"
        grep -F 'OK (1 test)' "$log"
        if grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$log"; then exit 1; fi
    done
done

# Run original native baseline capture only after candidate and process-death evidence are saved.
bash scripts/c03_baseline_visual.sh "$profile"
