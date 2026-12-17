#!/usr/bin/env python3
"""D048 intermediate checkpoint: existing baseline and approved native test evidence.
Not final D1 or permission to distribute APK."""
from pathlib import Path
import hashlib, json, re, struct, sys
import quality_gate as qc
from qa_gate_041 import EXTRA_ANDROID
from qa_voice_041 import require

FRAME_ANDROID=frozenset("com.velaelina.cards.C00FrameCaptureTest."+name for name in (
    "FRAME01_rejectHomeEvenIfOraclePixelLooksCorrect",
    "FRAME02_rejectPreviousHeaderGeneration",
    "FRAME03_badPixelOnMatchingFrameMustFailWithoutRetry",
    "FRAME04_deadlineAndLateFrameFailClosed",
    "FRAME05_correctFrameAcceptedWithoutRetry",
    "FRAME06_markerDoesNotMoveMeasuredNodeAndChangesWithGeneration",
))

def verify_frame_evidence(directory):
    """Check actual captured bytes, not just a success flag or log message."""
    directory=Path(directory)
    pngs=list(directory.rglob("*.png")); metadata=list(directory.rglob("*.json"))
    require(bool(pngs),"Missing native frame evidence")
    require({p.with_suffix(".json") for p in pngs}==set(metadata),
            "Unpaired PNG/JSON frame evidence")
    seen={}
    for png in pngs:
        name=png.stem
        require(name not in seen,"Duplicate frame evidence name: "+name)
        try:
            data=png.read_bytes()
            m=json.loads(png.with_suffix(".json").read_text())
            require(m.get("name")==name,"Frame evidence name mismatch: "+name)
            require(data[:8]==b"\x89PNG\r\n\x1a\n" and len(data)>=24
                    and struct.unpack(">II",data[16:24])==(m["bitmapWidth"],m["bitmapHeight"])
                    and m["bitmapWidth"]>0 and m["bitmapHeight"]>0,
                    "Invalid frame PNG dimensions: "+name)
            require(hashlib.sha256(data).hexdigest()==m["sha256"],
                    "Frame evidence digest mismatch: "+name)
            frame=m.get("frame")
            if name.endswith("-frame"):
                require(isinstance(frame,dict) and frame.get("matched") is True
                        and type(frame.get("generation")) is int and 0<=frame["generation"]<=0xffffff
                        and type(frame.get("elapsedMs")) is int and 0<=frame["elapsedMs"]<5000,
                        "Invalid accepted frame identity/deadline: "+name)
            elif name.endswith("-rejected-first"):
                require(isinstance(frame,dict) and frame.get("matched") is False,
                        "Invalid rejected frame record: "+name)
            seen[name]=m
        except (OSError,ValueError,TypeError,KeyError,AttributeError,struct.error) as e:
            raise ValueError("Invalid native frame evidence "+name+": "+str(e)) from e
    for name in ("m04-steering","hdr01-4","hdr01-6","hdr01-7","hdr01-8"):
        require(name in seen and name+"-frame" in seen,"Missing required frame pair: "+name)
        require(seen[name]["sha256"]==seen[name+"-frame"]["sha256"],
                "Inspected screenshot differs from identified frame: "+name)
    require(len([n for n in seen if re.fullmatch(r"frame-fixture-\d+-frame",n)])==2,
            "Missing real generation fixture captures")
    return sorted(seen)


def main():
    report=qc.Report()
    plan=qc.policy(Path(qc.PLAN),report)
    if plan:
        baseline=set(plan["android"])|{"com.velaelina.cards."+x for x in EXTRA_ANDROID}
        require(len(baseline)==57,"Mandatory CI75 Android plan mismatch")
        marker=json.loads(Path("docs/quality/c-tests-C-03.json").read_text())
        require(len(marker["unit_tests"])==2 and len(marker["android_tests"])==8,"C03 plan incomplete")
        for label in ("unit-online","unit-offline"):
            qc.junit(Path("qa-reports")/label,set(plan["unit"])|set(marker["unit_tests"]),report,label)
        for profile in ("default","compact"):
            qc.junit(Path("qa-reports")/profile/"xml",baseline|FRAME_ANDROID|set(marker["android_tests"]),report,profile)
            try:
                verify_frame_evidence(Path("qa-reports")/profile/"frame-evidence")
            except (ValueError,OSError) as exc:
                report.add("FRAME_EVIDENCE","C00",profile,"complete frame pairs",str(exc),"Inspect actual capture.")
        qc.artifact(Path("app/build/outputs/apk/debug/app-debug.apk"),Path("apk-sha256.txt"),report)
    out=Path("qa-reports/recovery-checkpoint.json")
    out.parent.mkdir(parents=True,exist_ok=True)
    data={"status":report.status,"findings":report.findings,"checkpoint":"C03 diagnostic; NOT D1 or release"}
    out.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n")
    print(json.dumps(data,ensure_ascii=False,indent=2))
    return 0 if report.status=="PASS" else 1

if __name__=="__main__":
    sys.exit(main())
