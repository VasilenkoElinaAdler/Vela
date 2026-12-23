#!/usr/bin/env bash
# Diagnostic only: a real Gradle-connected test followed by an actual ADB server
# reset mid-transfer. No app/QA audio change; do not treat as full D1 evidence.
set -euo pipefail
profile="$1"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="$PWD/transport-reconnect/$profile"
mkdir -p "$out/bin"
adb wait-for-device
for i in $(seq 1 30); do
  if [[ "$(timeout 5s adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
  sleep 2
done
test "$(timeout 5s adb shell getprop sys.boot_completed | tr -d '\r')" = 1
adb shell svc wifi disable
adb shell svc data disable
if [[ "$profile" == compact ]]; then
  adb shell wm size 720x1280
  adb shell wm density 320
  adb shell settings put system font_scale 1.3
fi
adb shell wm size > "$out/size.txt"
adb shell wm density > "$out/density.txt"
adb shell settings get system font_scale > "$out/font.txt"
adb shell mkdir -p /data/local/tmp/vela-c00-diag
adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
export VELA_NATIVE_SESSION="$out/frame-session.json"
python3 scripts/native_adb_session.py prepare "$VELA_NATIVE_SESSION"
gradle --no-daemon :app:connectedDebugAndroidTest --rerun \
  -Pandroid.testInstrumentationRunnerArguments.class=com.velaelina.cards.ReleaseFixLayoutUiTest#primaryMatrix \
  -Pandroid.testInstrumentationRunnerArguments.velaC00PixelDiagnostics=true | tee "$out/gradle.txt"
python3 - <<'PY'
import xml.etree.ElementTree as ET
from pathlib import Path
roots=[ET.parse(p).getroot() for p in Path("app/build/outputs/androidTest-results/connected").rglob("TEST-*.xml")]
assert sum(int(t.attrib["tests"]) for t in roots)==1
assert all(int(t.attrib.get(k,0))==0 for t in roots for k in ("failures","errors","skipped"))
print("Actual Gradle Android primaryMatrix test: PASS")
PY
cp -r app/build/outputs/androidTest-results/connected "$out/xml"
export REAL_ADB
REAL_ADB=$(command -v adb)
export CUT_FLAG="$out/actual-adb-server-reset.json"
cat > "$out/bin/adb" <<'PY'
#!/usr/bin/env python3
import json, os, subprocess, sys
from pathlib import Path
args=sys.argv[1:]
flag=Path(os.environ["CUT_FLAG"])
real=os.environ["REAL_ADB"]
if args and "tar -cf - " in args[-1] and not flag.exists():
    p=subprocess.Popen([real,*args],stdout=subprocess.PIPE)
    first=p.stdout.read(8192)
    if len(first)!=8192:
        raise SystemExit("Failed to start actual ADB archive stream")
    sys.stdout.buffer.write(first)
    sys.stdout.buffer.flush()
    # Cut the actual ADB host-server connection; the emulator process is not
    # stopped/rebooted; do not substitute a synthetic stream error.
    subprocess.run([real,"kill-server"],check=True,timeout=10)
    remainder,_=p.communicate(timeout=15)
    flag.write_text(json.dumps({"actual_server_reset":True,"adb_exit":p.returncode,"initial_bytes":len(first),"discarded_buffer_bytes":len(remainder)})+"\n")
    print("ACTUAL ADB SERVER RESET during native tar; client exit",p.returncode,file=sys.stderr,flush=True)
    if p.returncode==0:
        raise SystemExit("Real ADB connection was not interrupted")
    sys.exit(p.returncode)
os.execv(real,[real,*args])
PY
chmod +x "$out/bin/adb"
PATH="$out/bin:$PATH" python3 scripts/collect_native_frames.py "$out/frames" 2>&1 | tee "$out/collect.log"
test -f "$CUT_FLAG"
grep -F 'transport attempt 2' "$out/collect.log"
python3 - "$profile" "$out" <<'PY' | tee "$out/result.txt"
import json,struct,hashlib,sys,re
from pathlib import Path
profile,folder=sys.argv[1:]; out=Path(folder)
states="home home-regata settings catalogue m01 m02 m03 m04 m05 m06 m06-stop m06-replay m07".split()
expected={f"rf-{lang}-{state}" for lang in ("es","en","fr","ru") for state in states}
frames=out/"frames"
width,height=map(int,re.findall(r"(\d+)x(\d+)",(out/"size.txt").read_text())[-1])
density=int(re.findall(r"(\d+)",(out/"density.txt").read_text())[-1])
font=(out/"font.txt").read_text().strip()
font=1.0 if font=="null" else float(font)
assert {p.stem for p in frames.glob("*.png")}==expected
assert {p.stem for p in frames.glob("*.json")}==expected
for name in expected:
    b=(frames/(name+".png")).read_bytes()
    meta=json.loads((frames/(name+".json")).read_text())
    assert b[:8]==b"\x89PNG\r\n\x1a\n" and struct.unpack(">II",b[16:24])==(width,height)
    assert meta["name"]==name and meta["sha256"]==hashlib.sha256(b).hexdigest()
    assert meta["densityDpi"]==density and abs(meta["fontScale"]-font)<.01
reset=json.loads((out/"actual-adb-server-reset.json").read_text())
assert reset["actual_server_reset"] and reset["adb_exit"]!=0
print(f"PASS {profile}: real Gradle native test 1/1; actual ADB server interruption; 104/104 original files on same Android boot; 52 exact capture pairs.")
PY
