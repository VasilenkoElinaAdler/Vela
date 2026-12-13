#!/usr/bin/env bash
# VE-C-00 rev.3 diagnostic only. Original test assertions, profiles and 8m bound.
set -euo pipefail
profile="$1"
case "$profile" in default|compact) ;; *) exit 2;; esac
out="pixel-evidence/$profile"
mkdir -p "$out"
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
[[ "$ready" == 1 ]]
timeout 15s adb shell svc wifi disable
timeout 15s adb shell svc data disable
if [[ "$profile" == compact ]]; then
    adb shell wm size 720x1280
    adb shell wm density 320
    adb shell settings put system font_scale 1.3
fi
adb shell mkdir -p /data/local/tmp/vela-c00-diag
{
    echo "HEAD=$GITHUB_SHA RUN=$GITHUB_RUN_ID ATTEMPT=$GITHUB_RUN_ATTEMPT PROFILE=$profile"
    adb shell wm size
    adb shell wm density
    adb shell settings get system font_scale
    adb shell getprop ro.build.fingerprint
    adb shell settings get global window_animation_scale
    adb shell settings get global transition_animation_scale
    adb shell settings get global animator_duration_scale
} > "$out/device.txt"

classes='com.velaelina.cards.IntegrationMissionScreenTest#steeringRendersBothTargetSidesAndUsesSharedNavigation,com.velaelina.cards.SharedHeaderTest#HDR01_actualSymbolSpansMatchForEveryMissionSize'
overall=0
# Two targeted observations per profile, plus original full test ordering in
# Compact where the failures occurred. These are diagnostics, not acceptance.
modes=(targeted-1 targeted-2)
if [[ "$profile" == compact ]]; then modes+=(full-context); fi
for mode in "${modes[@]}"; do
    dest="$out/$mode"
    mkdir -p "$dest/screens"
    # Only our shell-owned diagnostic files on this dedicated emulator.
    adb shell 'rm -f /data/local/tmp/vela-c00-diag/*.png /data/local/tmp/vela-c00-diag/*.json'
    adb logcat -c
    adb logcat -v threadtime > "$dest/logcat-live.txt" 2>&1 &
    pid=$!
    args=(-Pandroid.testInstrumentationRunnerArguments.velaC00PixelDiagnostics=true)
    if [[ "$mode" != full-context ]]; then
        args+=("-Pandroid.testInstrumentationRunnerArguments.class=$classes")
    fi
    rm -rf app/build/reports/androidTests/connected app/build/outputs/androidTest-results/connected
    rc=0
    timeout --signal=TERM --kill-after=20s 8m gradle --no-daemon :app:connectedDebugAndroidTest --rerun "${args[@]}" > "$dest/gradle.txt" 2>&1 || rc=$?
    printf '%s\n' "$rc" > "$dest/gradle-exit.txt"
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
    adb logcat -d -v threadtime > "$dest/logcat-tail.txt" 2>&1 || true
    timeout 20s adb shell dumpsys window > "$dest/window-after.txt" 2>&1 || true
    timeout 20s adb shell dumpsys activity > "$dest/activity-after.txt" 2>&1 || true
    if [[ -d app/build/outputs/androidTest-results/connected ]]; then
        mkdir -p "$dest/xml"
        cp -r app/build/outputs/androidTest-results/connected/. "$dest/xml/"
    fi
    if [[ -d app/build/reports/androidTests/connected ]]; then
        mkdir -p "$dest/html"
        cp -r app/build/reports/androidTests/connected/. "$dest/html/"
    fi
    pull=0
    timeout 30s adb pull /data/local/tmp/vela-c00-diag/. "$dest/screens/" > "$dest/pull.txt" 2>&1 || pull=$?
    echo "$pull" > "$dest/pull-exit.txt"
    evidence=0
    python3 - "$dest" "$mode" "$rc" <<'PY' || evidence=$?
from pathlib import Path
import hashlib, json, struct, sys, xml.etree.ElementTree as ET
dest=Path(sys.argv[1]); mode=sys.argv[2]; rc=int(sys.argv[3])
screens=dest/"screens"
errors=[]; captures=[]
for png in sorted(screens.rglob("*.png")):
    meta=png.with_suffix(".json")
    try:
        data=png.read_bytes(); m=json.loads(meta.read_text())
        assert data[:8]==b"\x89PNG\r\n\x1a\n"
        assert struct.unpack(">II",data[16:24])==(m["bitmapWidth"],m["bitmapHeight"])
        assert hashlib.sha256(data).hexdigest()==m["sha256"]
        captures.append({"name":png.stem,"bytes":len(data),"sha256":m["sha256"]})
    except Exception as e: errors.append(f"{png.name}: {e}")
names={x["name"] for x in captures}
if "m04-steering" not in names or "hdr01-4" not in names:
    errors.append("Required initial captures missing")
if rc==0 and not {"hdr01-4","hdr01-6","hdr01-7","hdr01-8"}<=names:
    errors.append("Successful test must include all four header captures")
cases={}
for xml in (dest/"xml").rglob("TEST-*.xml"):
    for tc in ET.parse(xml).iter("testcase"):
        key=tc.get("classname","")+"."+tc.get("name","")
        if key in cases: errors.append("Duplicate case "+key)
        cases[key]= "FAIL" if tc.find("failure") is not None or tc.find("error") is not None else "SKIP" if tc.find("skipped") is not None else "PASS"
expected={
"com.velaelina.cards.IntegrationMissionScreenTest.steeringRendersBothTargetSidesAndUsesSharedNavigation",
"com.velaelina.cards.SharedHeaderTest.HDR01_actualSymbolSpansMatchForEveryMissionSize"}
if not expected<=cases.keys(): errors.append("Target test result missing")
if mode!="full-context" and set(cases)!=expected: errors.append("Unexpected targeted test set")
if mode=="full-context" and len(cases)!=57: errors.append("Full context missing mandatory records")
if any(v!="PASS" for v in cases.values()) and rc==0: errors.append("Inconsistent Gradle exit")
report={"mode":mode,"gradle_exit":rc,"captures":captures,"cases":cases,"evidence_errors":errors,
        "acceptance":"DIAGNOSTIC_ONLY"}
(dest/"diagnostic.json").write_text(json.dumps(report,indent=2)+"\n")
print(json.dumps(report,indent=2))
raise SystemExit(bool(errors))
PY
    if [[ "$rc" != 0 || "$pull" != 0 || "$evidence" != 0 ]]; then overall=1; fi
    tail -n 25 "$dest/gradle.txt"
done
exit "$overall"
