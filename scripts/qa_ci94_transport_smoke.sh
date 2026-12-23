#!/usr/bin/env bash
# Isolated diagnostic only. The previous native captures are TRANSFER FIXTURES,
# never candidate gameplay evidence. Four copies stress the ADB transfer.
set -euo pipefail
out=transport-smoke
mkdir -p "$out" "$out/source" "$out/bin"
python3 - <<'PY'
import hashlib,json,zipfile
from pathlib import Path
src=Path("transport-smoke/source")
with zipfile.ZipFile("fixture-report.zip") as z:
    names=[n for n in z.namelist() if "/default/frame-evidence/" in "/"+n and n.endswith(".png")]
    if len(names)!=234:
        raise ValueError(f"Expected 234 source PNGs, got {len(names)}")
    for n in names:
        b=z.read(n); name=Path(n).stem
        meta=json.loads(z.read(n[:-4]+".json"))
        assert meta["name"]==name and meta["sha256"]==hashlib.sha256(b).hexdigest()
        for i in range(4):
            stem=name if i==0 else f"stress-{i}-{name}"
            (src/(stem+".png")).write_bytes(b)
            if i==0:
                (src/(stem+".json")).write_bytes(z.read(n[:-4]+".json"))
            else:
                meta["name"]=stem
                (src/(stem+".json")).write_text(json.dumps(meta))
assert len(list(src.iterdir()))==1872
print("QA transfer fixtures: 936 PNG/JSON pairs; bytes",sum(p.stat().st_size for p in src.iterdir()))
PY
adb wait-for-device
adb shell mkdir -p /data/local/tmp/vela-c00-diag
adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
tar -cf "$out/fixtures.tar" -C "$out/source" .
adb shell -T 'cd /data/local/tmp/vela-c00-diag && tar -xf -' < "$out/fixtures.tar"
# Also transfer one newly captured emulator frame, not an app gameplay capture.
adb exec-out screencap -p > "$out/source/emulator-smoke.png"
python3 - <<'PY'
import json,hashlib
from pathlib import Path
p=Path("transport-smoke/source/emulator-smoke.png")
b=p.read_bytes()
assert b[:8]==b"\x89PNG\r\n\x1a\n" and len(b)>100
p.with_suffix(".json").write_text(json.dumps({"name":p.stem,"sha256":hashlib.sha256(b).hexdigest()}))
PY
adb push "$out/source/emulator-smoke.png" /data/local/tmp/vela-c00-diag/
adb push "$out/source/emulator-smoke.json" /data/local/tmp/vela-c00-diag/
python3 scripts/collect_native_frames.py "$out/normal" | tee "$out/normal.log"
export REAL_ADB
REAL_ADB=$(command -v adb)
export INTERRUPTED_FLAG="$PWD/$out/first-transfer-interrupted"
# The first real archive from the Android emulator is interrupted. All source
# manifest calls and the second transfer are unmodified real ADB operations.
cat > "$out/bin/adb" <<'WRAPPER'
#!/usr/bin/env bash
set -euo pipefail
if [[ "$*" == *"tar -cf - "*.png* ]] && [[ ! -e "$INTERRUPTED_FLAG" ]]; then
    touch "$INTERRUPTED_FLAG"
    "$REAL_ADB" "$@" | head -c 8192
    exit 1
fi
exec "$REAL_ADB" "$@"
WRAPPER
chmod +x "$out/bin/adb"
PATH="$PWD/$out/bin:$PATH" python3 scripts/collect_native_frames.py "$out/retry" 2>&1 | tee "$out/retry.log"
test -f "$INTERRUPTED_FLAG"
grep -F 'transport attempt 2' "$out/retry.log"
python3 - <<'PY' | tee "$out/result.txt"
import hashlib
from pathlib import Path
root=Path("transport-smoke")
def hashes(p):
    return {f.name:hashlib.sha256(f.read_bytes()).hexdigest() for f in p.iterdir()}
a=hashes(root/"source")
assert len(a)==1874 and a==hashes(root/"normal")==hashes(root/"retry")
print("PASS: 1874/1874 exact files in each real-emulator transfer; retry recovered injected interruption; no gameplay admission.")
PY
