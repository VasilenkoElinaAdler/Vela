#!/usr/bin/env python3
"""D048 intermediate checkpoint: existing baseline and approved native test evidence.
Not final D1 or permission to distribute APK."""
from pathlib import Path
import hashlib, json, os, re, struct, sys, subprocess
import quality_gate as qc
import audio_inventory as ai
from qa_gate_041 import EXTRA_ANDROID
from qa_voice_041 import require, dictionary, verify
from prepare_audio_assets import prepare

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


def verify_m04_wallclock(directory):
    directory=Path(directory)
    for i in range(5):
        for label in ("initial","phase-600","phase-1550","phase-2800","phase-3900","phase-4600","interactive"):
            name=f"c04-wall-{i}-{label}"
            m=json.loads(next(directory.rglob(name+".json")).read_text())
            f=m["frame"]; t=f["trace"]
            require(t["attempt"]==i and f["captureBefore"]<=f["captureAfter"],"M04 capture identity")
            require(f["demoArrow"]==(label!="interactive"),"M04 visible arrow state")
            require(abs((t["end"]-t["start"])/1e6-t["durationMs"])<0.001,"M04 monotonic trace discrepancy")
            require(4940<=t["durationMs"]<=5460 and 940<=t["initialHoldMs"]<=1460 and 840<=t["resultHoldMs"]<=1360,"M04 measured duration/holds")
            samples=t["samples"]
            require(len(samples)>=10 and all(a["before"]<=a["after"] for a in samples),"Missing real screenshot samples")
            require(all(a["after"]<=b["before"] for a,b in zip(samples,samples[1:])),"M04 samples not monotonic")
            require(any(a["red"] for a in samples) and not samples[-1]["red"],"M04 visible transition missing")
    return True


def audio_test_evidence(data,head,run,attempt,registration):
    require(data.get('schema')==1 and data.get('candidate_sha')==head and data.get('run_id')==run and data.get('run_attempt')==attempt,'Wrong audio test report identity')
    expected=set(registration['python_tests']);passed=data.get('passed',[])
    require(bool(expected) and set(passed)==expected and len(passed)==len(expected) and data.get('tests')==len(expected),'Missing/extra mandatory audio test IDs')
    require(all(data.get(k)==0 for k in ('failures','errors','skips','unexpected_successes','expected_failures')),'Audio test did not pass')


def audio_oracle_evidence(root):
    from audio_android_oracle import expected_android
    from qa_voice_041 import _verify
    source=root/'app/src/main/audio_library';overlay=root/'qa-reports/voice-library'
    _,_,plan,manifest,prov,prov_sha=_verify(source,overlay,root=root)
    expected=expected_android(plan,manifest,source,root/'app/src/main/assets',prov,prov_sha)
    file=root/'app/build/generated/velaAudioTestAssets/audio-expected.json'
    require(ai.strict_json(file.read_bytes())==expected,'AndroidTest oracle differs from trusted plan')
    import zipfile
    with zipfile.ZipFile(root/'app/build/outputs/apk/debug/app-debug.apk') as z:
        require('assets/audio-expected.json' not in z.namelist(),'Test oracle in production APK')
    with zipfile.ZipFile(root/'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk') as z:
        require(z.read('assets/audio-expected.json')==file.read_bytes(),'AndroidTest APK oracle differs')
    report=root/'qa-reports/audio-oracle-sha256.json';report.write_text(json.dumps({'sha256':ai.digest(file.read_bytes()),'provenance_sha256':prov_sha},indent=2)+'\n')


def release_report(data,head,run,attempt):
    require(data.get("candidate_sha")==head and data.get("run_id")==run and data.get("run_attempt")==attempt,"Release diagnostic identity mismatch")
    require(data.get("mode")=="ci" and data.get("status") in ("FAIL","BLOCKED"),"QA did not remain separate from release")
    require(data.get("sections",{}).get("technical")=="PASS","Release diagnostic lacks technical PASS")
    require(data.get("sections",{}).get("manual")=="BLOCKED","Manual release gate not BLOCKED")

def main():
    report=qc.Report()
    root=Path.cwd()
    qc.ci(root,report)
    plan=qc.policy(Path(qc.PLAN),report)
    if plan:
        baseline=set(plan["android"])|{"com.velaelina.cards."+x for x in EXTRA_ANDROID}
        require(len(baseline)==57,"Mandatory CI75 Android plan mismatch")
        scopes=json.loads(Path("docs/quality/version-c-scopes.json").read_text())["packages"]
        unit=set()
        android=set()
        for package in ("C-01","C-02","C-03","C-04","C-05"):
            expected=scopes[package]
            marker=json.loads(Path("docs/quality/c-tests-"+package+".json").read_text())
            require(set(marker["unit_tests"])==set(expected["unit_tests"]) and set(marker["android_tests"])==set(expected["android_tests"]), "Incomplete mandatory test plan "+package)
            unit.update(marker["unit_tests"])
            android.update(marker["android_tests"])
        unit.update({"com.velaelina.cards.PartsLessonTest.releaseFixRudderToleranceDoesNotStealVisibleStern",
                     "com.velaelina.cards.M06AttemptStateTest.releaseFixCancelledViewingAndFreshTaskMarker",
                     "com.velaelina.cards.VelaAdaptiveLayoutTest.geometryFontScalePreservesProvenEnvelope"})
        android.add("com.velaelina.cards.ReleaseFixLayoutUiTest.primaryMatrix")
        android.update("com.velaelina.cards.ReleaseFixJourneyUiTest."+lang+"_all43" for lang in ("ES","EN","FR","RU"))
        for label in ("unit-online","unit-offline"):
            qc.junit(Path("qa-reports")/label,set(plan["unit"])|unit,report,label)
        for profile in ("default","compact"):
            qc.junit(Path("qa-reports")/profile/"xml",baseline|FRAME_ANDROID|android|{"com.velaelina.cards.M04WallClockTest.fiveAttemptsOnRealFrameClock","com.velaelina.cards.M04DemoLifecycleTest.processDeathPersistence","com.velaelina.cards.M06LessonTest.processDeathPersistence"},report,profile)
            try:
                verify_frame_evidence(Path("qa-reports")/profile/"frame-evidence")
                verify_m04_wallclock(Path("qa-reports")/profile/"frame-evidence")
                directory=Path("qa-reports")/profile/"process-death"
                require((directory/"candidate-sha.txt").read_text().strip()==os.environ["GITHUB_SHA"],"Process death candidate mismatch")
                expected=hashlib.sha256(Path("app/build/outputs/apk/debug/app-debug.apk").read_bytes()).hexdigest()
                require((directory/"apk-sha256.txt").read_text().split()[0]==expected,"Process death APK mismatch")
                for mission in ("m04","m06"):
                    for state in ("pending","complete"):
                        prefix=f"{mission}-{state}"
                        trace=(directory/(prefix+"-pids.txt")).read_text()
                        oracle=(directory/(prefix+"-oracle.txt")).read_text().splitlines()
                        require(len(oracle)>=9 and oracle[0].isdigit(),"Missing durable seed")
                        require("live_pid="+oracle[0]+"\n" in trace and "absent_after_force_stop=yes\n" in trace and "restore_pass=yes\n" in trace,"Missing live kill and restore "+prefix)
                        seed=(directory/(prefix+"-seed.txt")).read_text()
                        restore=(directory/(prefix+"-restore.txt")).read_text()
                        require("OK (1 test)" not in seed,"Seed finished normally "+prefix)
                        require("OK (1 test)" in restore and not any(x in restore for x in ("FAILURES!!!","INSTRUMENTATION_FAILED","INSTRUMENTATION_ABORTED")),"Missing real restore "+prefix)
            except (ValueError,OSError,StopIteration,KeyError,TypeError,IndexError) as exc:
                report.add("FRAME_EVIDENCE","C00",profile,"complete frame pairs",str(exc),"Inspect actual capture.")
        qc.artifact(Path("app/build/outputs/apk/debug/app-debug.apk"),Path("apk-sha256.txt"),report)
    try:
        head=qc.git(root,"rev-parse","HEAD")
        run=os.environ.get("GITHUB_RUN_ID")
        attempt=os.environ.get("GITHUB_RUN_ATTEMPT")
        registration=ai.registration(qc.git(root,"show","1d3bc47a88b0ee322efa62c9f85ef13ffec6cbcc:docs/VERSION_C_CONTROL.md"))
        require(ai.registration((root/"docs/VERSION_C_CONTROL.md").read_text())==registration,"Changed reviewed audio registration")
        audio_test_evidence(qc.load_json(root/"qa-reports/audio-inventory-tests.json"),head,run,attempt,registration)
        for key in ("QC_LOCALIZATION","QC_QA_VOICE","QC_QA_TESTS"):
            require(os.environ.get(key)=="success",key+" not successful")
        overlay=Path("qa-reports/voice-library")
        verify(Path("app/src/main/audio_library"),overlay,dictionary(Path("docs/localization/MASTER_DICTIONARY.csv")))
        runtime,packed,pending=prepare(library=overlay,qa=True)
        require(runtime["clips"],"Expected nonempty registered QA inventory")
        subprocess.run(["python3","scripts/verify_audio_apk.py","app/build/outputs/apk/debug/app-debug.apk","--qa-library",str(overlay)],check=True)
        try:
            prepare(library=overlay,qa=True,require_licensed=True)
        except ValueError as exc:
            require("Release blocked" in str(exc),"Unexpected release check failure")
        else:
            raise ValueError("QA overlay accepted by release gate")
        from release_fix_matrix_gate import verify as verify_release_fix_matrix
        verify_release_fix_matrix()
        audio_oracle_evidence(root)
        release_report(qc.load_json(root/"qa-reports/quality-gate.json"),head,run,attempt)
    except (OSError,ValueError,TypeError,KeyError,AttributeError,subprocess.CalledProcessError) as exc:
        report.add("RECOVERY_AUDIO_OR_STEPS","D041/D048","candidate","passing steps and QA-only rights",str(exc),"Resolve before D1.","BLOCKED")
    out=Path("qa-reports/recovery-checkpoint.json")
    out.parent.mkdir(parents=True,exist_ok=True)
    data={"status":report.status,"findings":report.findings,"candidate_sha":os.environ.get("GITHUB_SHA"),"run_id":os.environ.get("GITHUB_RUN_ID"),"run_attempt":os.environ.get("GITHUB_RUN_ATTEMPT"),"checkpoint":"C01-C05 diagnostic; NOT D1 or release"}
    out.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n")
    print(json.dumps(data,ensure_ascii=False,indent=2))
    return 0 if report.status=="PASS" else 1

if __name__=="__main__":
    sys.exit(main())
