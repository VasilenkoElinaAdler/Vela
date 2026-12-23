#!/usr/bin/env bash
# VE-C-00 rev5: original complete profile run, with test-only capture enabled.
# Preserve the original invocation, deadlines, profile settings, and exit status.
set -euo pipefail
profile="$1"
signing_status="$2"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="qa-reports/$profile"
mkdir -p "$out/frame-evidence"
export VELA_NATIVE_SESSION="$out/frame-session.json"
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
python3 scripts/native_adb_session.py prepare "$VELA_NATIVE_SESSION"
exec "$C00_REAL_GRADLE" "$@" -Pandroid.testInstrumentationRunnerArguments.velaC00PixelDiagnostics=true
SHIM
chmod 700 "$shim/gradle"
rc=0
PATH="$shim:$PATH" bash scripts/run_qa_android_profile.sh "$profile" "$signing_status" || rc=$?
printf '%s\n' "$rc" > "$out/frame-original-exit.txt"
# Collect before emulator shutdown, even for an original failing run.
# CI94-TRANSPORT: verify the source snapshot and all bytes; retry only transport.
pull=0
python3 scripts/collect_native_frames.py "$out/frame-evidence" > "$out/frame-pull.txt" 2>&1 || pull=$?
cat "$out/frame-pull.txt"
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


# Separate candidate native lifecycle evidence on the same profile.
# Frozen B evidence is collected in independent fresh preflight jobs.
# C APK already survived the complete Gradle instrumentation run.
bash scripts/d048_process_death.sh "$profile"
sha256sum -c apk-sha256.txt
