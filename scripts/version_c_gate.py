#!/usr/bin/env python3
"""Decision 042: report-only C technical/independent review evidence.
No APK upload, release permit or branch-protection claim."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import re
import tempfile
import hashlib
import struct
import quality_gate as qc
from qa_gate_041 import EXTRA_ANDROID, review_state, gh
from qa_voice_041 import dictionary, verify
from prepare_audio_assets import prepare
import audio_inventory as ai

ROOT=Path(__file__).resolve().parents[1]
BASE="9147d0a662ac00e6d6b94d7843d54d625fbcd66d"
C="development/version-c"
FOUNDATION="feature/c00-foundation"
REPO="VasilenkoElinaAdler/Vela"
FROZEN={
    "baseline/version-a":"99c82d7aff79b85ed920ffc1f353768011f75801",
    "baseline/version-b":BASE,
    "development/version-b":"c6b191805d8f48239d1c0c72734aec0bb79aa1b4",
    "qa/vela-b-041":BASE,
    "main":"4120f41193b0e22c118399ac813833c74267f7ea",
}
SCOPES="docs/quality/version-c-scopes.json"
CONTROL_PREFIX="control/c-scope-"
# Only the central integrator, with a recorded owner command and independent
# PR review, may use this docs-only route. CI validates shape, not consent.
CONTROL_PATHS=frozenset((SCOPES,"docs/DECISIONS.md","docs/STATUS.md",
    "docs/VERSION_C_CONTROL.md","docs/QA_GATE.md","docs/ACCEPTANCE_MATRIX.csv"))
PACKAGES={
    "feature/c01-ui":"C-01","feature/c02-menu":"C-02",
    "fix/c03-m05":"C-03","fix/c04-m04":"C-04","feature/c05-m06":"C-05",
}
# One-time reviewed correction route; not an authorization for a functional package.
FRAME_BRANCH="fix/c00-frame-sync-r5"
FRAME_BASE="9d4909a821a674d0a8bc923214df11ec8c2c61a1"
FRAME_SOURCE="6dffe7301bef74ea196dbacb4070acb0b65ed87a"
FRAME_BLOBS={
    "app/src/androidTest/java/com/velaelina/cards/C00FrameCapture.kt": "d08cbadf85477557e85d411a82e5e1407667bd1a",
    "app/src/androidTest/java/com/velaelina/cards/C00FrameCaptureTest.kt": "028df7e0eaef29fd06abc7c1c5036b5c4711b484",
    "app/src/androidTest/java/com/velaelina/cards/IntegrationMissionScreenTest.kt": "7626150bf62bcf9184802bac3c61be814b013a0e",
    "app/src/androidTest/java/com/velaelina/cards/SharedHeaderTest.kt": "37e465304aa9507326a2f7310a1cf860f1b86c6c"
}
FRAME_PATHS=frozenset(FRAME_BLOBS)|frozenset((
    ".github/workflows/version-c.yml","scripts/version_c_gate.py",
    "scripts/test_version_c_gate.py","scripts/run_c00_frame_profile.sh",
    "docs/DECISIONS.md","docs/STATUS.md","docs/VERSION_C_CONTROL.md",
))
FRAME_RESERVED=frozenset((
    "app/src/androidTest/java/com/velaelina/cards/C00FrameCapture.kt",
    "app/src/androidTest/java/com/velaelina/cards/C00FrameCaptureTest.kt",
    "scripts/run_c00_frame_profile.sh",
))
FRAME_ANDROID=frozenset("com.velaelina.cards.C00FrameCaptureTest."+name for name in (
    "FRAME01_rejectHomeEvenIfOraclePixelLooksCorrect",
    "FRAME02_rejectPreviousHeaderGeneration",
    "FRAME03_badPixelOnMatchingFrameMustFailWithoutRetry",
    "FRAME04_deadlineAndLateFrameFailClosed",
    "FRAME05_correctFrameAcceptedWithoutRetry",
    "FRAME06_markerDoesNotMoveMeasuredNodeAndChangesWithGeneration",
))
AUDIO_BRANCH='fix/ve-c-audio-01'
AUDIO_REGISTRATION_HEAD='a9d4be09a3dc5676687fbccfe025354752202769'
AUDIO_PRE_REGISTRATION_BASE='9ee08862360e2eb649983019a5499c1089139715'
AUDIO_RESERVED=frozenset((ai.POLICY_FILE,ai.REFERENCE_FILE,'scripts/audio_inventory.py','scripts/audio_android_oracle.py','scripts/test_audio_inventory.py','scripts/qa_voice_041.py','scripts/prepare_audio_assets.py','scripts/validate_localization_resources.py','scripts/qa_gate_041.py','scripts/test_qa_041.py','scripts/test_audio_assets.py','scripts/test_quality_gate.py','app/src/androidTest/java/com/velaelina/cards/MissionAssetTest.kt'))
C00_PATHS=frozenset((
    "AGENTS.md","DEVELOPMENT_PROTOCOL.md","docs/DECISIONS.md","docs/STATUS.md",
    "docs/QA_GATE.md","docs/ACCEPTANCE_MATRIX.csv","docs/VERSION_C_CONTROL.md",
    SCOPES,"scripts/version_c_gate.py","scripts/test_version_c_gate.py",
    ".github/workflows/version-c.yml",".github/workflows/version-c-admission.yml",
    "scripts/version_c_recovery.py",
))
def require(condition,message):
    if not condition: raise ValueError(message)
def git(*args):
    return subprocess.check_output(["git",*args],cwd=ROOT,text=True).strip()
def remote(branch):
    return git("rev-parse","refs/remotes/origin/"+branch)
def ancestor(base,head):
    return subprocess.run(["git","merge-base","--is-ancestor",base,head],cwd=ROOT).returncode==0
def check_paths(paths,allowed):
    require(bool(allowed),"No approved scope paths")
    extra=set(paths)-set(allowed)
    require(not extra,"Out of approved scope: "+", ".join(sorted(extra)))
def full_route(branch,event):
    return event=="push" and (branch in (FOUNDATION,C,FRAME_BRANCH,AUDIO_BRANCH) or branch in PACKAGES or
        (branch.startswith(CONTROL_PREFIX) and len(branch)>len(CONTROL_PREFIX)))

def test_ids(record):
    require(isinstance(record,dict),"Missing mandatory test registration")
    lists=[]
    for key in ("unit_tests","android_tests"):
        ids=record.get(key)
        require(isinstance(ids,list) and bool(ids) and all(isinstance(x,str) and
            re.fullmatch(r"[A-Za-z0-9_$.]+\.[A-Za-z0-9_$]+",x) for x in ids),
            "Exact mandatory test IDs required: "+key)
        require(len(ids)==len(set(ids)),"Duplicate mandatory test IDs: "+key)
        lists.append(set(ids))
    return tuple(lists)

def marker_path(package):
    return "docs/quality/c-tests-"+package+".json"

def package_scope(record):
    require(isinstance(record,dict) and record.get("authorized") is True,"Package has no approved implementation scope")
    require(isinstance(record.get("decision"),str) and record["decision"].strip(),"Missing Decision")
    require(type(record.get("revision")) is int and record["revision"]>0,"Missing scope revision")
    base=record.get("base_sha","")
    require(isinstance(base,str) and len(base)==40 and all(c in "0123456789abcdef" for c in base),"Missing exact approved base SHA")
    paths=record.get("paths")
    require(isinstance(paths,list) and bool(paths) and all(isinstance(p,str) and p and not p.startswith("/") and ".." not in p.split("/") and "*" not in p for p in paths),"Exact approved paths required")
    require(len(paths)==len(set(paths)),"Duplicate scope path")
    # Shared control policies may only be changed by separately authorized infrastructure.
    require(not (set(paths)&((C00_PATHS-{"docs/ACCEPTANCE_MATRIX.csv"})|FRAME_RESERVED|AUDIO_RESERVED)),"Reserved control path")
    require(not any(p.startswith(".github/") or p.startswith("scripts/quality_gate") or p in ("app/build.gradle.kts","gradle/libs.versions.toml") for p in paths),"Reserved CI/signing/dependency path")
    return base,paths
def check_control_manifest(previous,updated,current,paths):
    # No authorization may be self-supplied by a functional candidate.
    # A separate, reviewed control PR is the only registration route.
    for manifest in (previous,updated):
        require(isinstance(manifest,dict) and set(manifest)=={"schema","baseline","packages"},
                "Invalid control manifest structure")
        require(manifest["schema"]==1 and manifest["baseline"]==BASE,"C baseline or schema changed")
        require(isinstance(manifest["packages"],dict) and set(manifest["packages"])==set(PACKAGES.values()),
                "Control package IDs changed")
    if previous==updated:
        require(SCOPES not in paths,"Scope manifest change without a semantic change")
        return
    require(SCOPES in paths,"Authorization change missing from actual diff")
    for package,record in updated["packages"].items():
        old=previous["packages"][package]
        if record==old: continue
        require(isinstance(old,dict) and isinstance(record,dict),"Invalid package record")
        require(type(record.get("authorized")) is bool,"Explicit authorization state required")
        if record["authorized"] is False:
            require(old.get("authorized") is True,"Only existing authorization may be revoked")
            require(all(record.get(k)==old.get(k) for k in ("paths","unit_tests","android_tests")),
                "Revocation must preserve registered tests and scope history")
        base,allowed=package_scope(dict(record,authorized=True))
        test_ids(record)
        require(marker_path(package) in allowed,"Mandatory test marker must be an approved path")
        require(base==current,"Register authorization against exact current C HEAD")
        if old.get("revision") is not None:
            require(type(old.get("revision")) is int and record["revision"]>old["revision"],
                    "Changed authorization requires a new scope revision")
        require(set(record)=={"authorized","revision","decision","base_sha","paths","unit_tests","android_tests"},
                "Unexpected authorization fields")
def audio_registration_at(sha):
    return ai.registration(git('show',sha+':'+ai.CONTROL_FILE))

def check_audio_route(current,head,paths):
    # The reviewed registration itself must be merged, not supplied by the
    # candidate. This exact one-time route expires when C moves again.
    parents=git('rev-list','--parents','-n','1',current).split()
    require(parents==[current,AUDIO_PRE_REGISTRATION_BASE,AUDIO_REGISTRATION_HEAD], 'Audio route requires exact reviewed registration merge')
    require(git('rev-parse',current+'^{tree}')==git('rev-parse',AUDIO_REGISTRATION_HEAD+'^{tree}'),'Registered control tree changed')
    rec=audio_registration_at(current)
    require(rec['branch']==AUDIO_BRANCH and rec['pre_registration_base']==AUDIO_PRE_REGISTRATION_BASE and rec['owner_acceptance_comment']==7754472795 and rec['authorization_issue']==22,'Wrong audio authorization identity')
    require(head!=current and ancestor(current,head),'Audio candidate must descend from registered C')
    require(set(paths)==set(rec['paths']) and len(paths)==len(rec['paths']),'Audio scope must match exact registered paths')
    require(ai.registration((ROOT/ai.CONTROL_FILE).read_text(encoding='utf-8'))==rec,'Candidate changed audio registration')
    ai.load_registry(ROOT,rec)
    return rec

def check_audio_control(before,after):
    require(ai.registration(before)==ai.registration(after),'Initial audio scope registration may not be rewritten')
    old=ai.data_revisions(before);new=ai.data_revisions(after)
    require(new[:len(old)]==old,'Previously approved audio data history changed')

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

def check_frozen():
    for ref,sha in FROZEN.items():
        require(remote(ref)==sha,"Frozen ref changed: "+ref)
def scope(branch):
    check_frozen()
    head=git("rev-parse","HEAD")
    require(ancestor(BASE,head),"C candidate does not contain CI75")
    c_head=remote(C)
    if branch==FOUNDATION:
        require(c_head==BASE or c_head==head,"C00 target moved; inspect before integration")
        paths=git("diff","--name-only","--no-renames",BASE,head).splitlines()
        check_paths(paths,C00_PATHS)
    elif branch==FRAME_BRANCH:
        require(c_head==FRAME_BASE and head!=c_head and ancestor(c_head,head),
                "One-time frame correction requires exact authorized C base")
        paths=git("diff","--name-only","--no-renames",c_head,head).splitlines()
        require(set(paths)==FRAME_PATHS,"Frame correction diff must equal approved exact paths")
        for path,blob in FRAME_BLOBS.items():
            require(git("ls-tree",head,path)=="100644 blob "+blob+"\t"+path,
                    "Reviewed frame blob or mode changed: "+path)
    elif branch==AUDIO_BRANCH:
        paths=git("diff","--name-only","--no-renames",c_head,head).splitlines()
        check_audio_route(c_head,head,paths)
    elif branch==C:
        require(head==c_head,"C checkout does not match remote C")
        paths=[]  # Integrated C is reviewed separately; no package scope claim.
    elif branch.startswith(CONTROL_PREFIX) and len(branch)>len(CONTROL_PREFIX):
        require(c_head!=BASE and head!=c_head and ancestor(c_head,head),
                "Control PR requires current integrated C base")
        paths=git("diff","--name-only","--no-renames",c_head,head).splitlines()
        require(bool(paths),"Empty control PR")
        check_paths(paths,CONTROL_PATHS)
        previous=json.loads(git("show",c_head+":"+SCOPES))
        updated=json.loads(git("show",head+":"+SCOPES))
        check_control_manifest(previous,updated,c_head,paths)
        if ai.CONTROL_FILE in paths:
            check_audio_control(git("show",c_head+":"+ai.CONTROL_FILE),git("show",head+":"+ai.CONTROL_FILE))
    elif branch in PACKAGES:
        require(ancestor(c_head,head),"Package must incorporate current C before review")
        # Never accept authorization supplied only by the candidate itself.
        manifest=json.loads(git("show",c_head+":"+SCOPES))
        record=manifest["packages"].get(PACKAGES[branch])
        base,allowed=package_scope(record)
        test_ids(record)
        require(marker_path(PACKAGES[branch]) in allowed,"Mandatory test marker not authorized")
        require(ancestor(base,c_head),"Approved scope base not in C history")
        paths=git("diff","--name-only","--no-renames",c_head,head).splitlines()
        check_paths(paths,allowed)
    else:
        raise ValueError("Unexpected branch: "+branch)
    return {"head":head,"target":c_head,"branch":branch,"paths":paths}

def extra_tests(branch,target,head):
    # A control PR must validate retained test IDs against its proposed registry,
    # not just the old registry. Otherwise it can orphan mandatory tests.
    registry_sha=head if branch==FOUNDATION or branch.startswith(CONTROL_PREFIX) else target
    registry=json.loads(git("show",registry_sha+":"+SCOPES))
    unit=set(); android=set()
    files=set(git("ls-tree","-r","--name-only",head).splitlines())
    base_files=set(git("ls-tree","-r","--name-only",target).splitlines())
    for package,record in registry["packages"].items():
        marker=marker_path(package)
        active=PACKAGES.get(branch)==package
        require(marker not in base_files or marker in files,"Landed mandatory marker removed: "+package)
        if marker not in files:
            require(not active,"Missing mandatory test marker: "+package)
            continue
        data=json.loads(git("show",head+":"+marker))
        require(set(data)=={"unit_tests","android_tests"},"Invalid test marker schema")
        u,a=test_ids(data);ru,ra=test_ids(record)
        require(u<=ru and a<=ra,"Unregistered mandatory test IDs: "+package)
        if active: require((u,a)==(ru,ra),"Incomplete active package test plan")
        if marker in base_files:
            bu,ba=test_ids(json.loads(git("show",target+":"+marker)))
            require(bu<=u and ba<=a,"Previously mandatory test removed")
        require(not (unit&u or android&a),"Duplicate mandatory ID across packages")
        unit.update(u);android.update(a)
    return unit,android

def required_android(baseline,additional):
    require(len(baseline)==57,"Mandatory CI75 Android plan mismatch")
    require(len(FRAME_ANDROID)==6 and not (set(baseline)&FRAME_ANDROID),
            "Frame plan collides with baseline")
    return set(baseline)|FRAME_ANDROID|set(additional)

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

def admission_evidence(data,head,target,run,attempt,branch):
    require(all(data.get(k)==v for k,v in {"candidate_sha":head,"target_sha":target,
        "run_id":run,"run_attempt":attempt,"branch":branch,"status":"PASS","technical":"PASS"}.items()),
        "Missing, failed or stale full CI evidence")
    require(isinstance(data.get("review"),dict) and data["review"].get("comment_id"),
        "Independent review evidence missing")

def admission(branch):
    require(os.environ.get("GITHUB_EVENT_NAME")=="pull_request","Admission only on PR event")
    scoped=scope(branch);head=scoped["head"];target=scoped["target"]
    review=exact_review(head,branch,target)
    runs=gh("-X","GET","repos/"+REPO+"/actions/workflows/version-c.yml/runs",
        "-f","event=push","-f","head_sha="+head,"-f","branch="+branch,"-f","per_page=100")
    matches=[r for r in runs["workflow_runs"] if r["head_sha"]==head and r["head_branch"]==branch and r["event"]=="push"]
    require(bool(matches),"No matching full push run")
    run=max(matches,key=lambda r:r["id"])
    require(run["status"]=="completed" and run["conclusion"]=="success","Latest full push run not successful")
    jobs=gh("repos/"+REPO+"/actions/runs/"+str(run["id"])+"/attempts/"+str(run["run_attempt"])+"/jobs")
    full=[j for j in jobs["jobs"] if j["name"]=="full"]
    require(len(full)==1 and full[0]["status"]=="completed" and full[0]["conclusion"]=="success",
        "Full job missing, skipped or failed")
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["gh","run","download",str(run["id"]),"--repo",REPO,"--name",
            "version-c-full-reports-"+str(run["run_attempt"]),"--dir",tmp],check=True)
        evidence=qc.load_json(Path(tmp)/"qa-reports/version-c-gate.json")
        admission_evidence(evidence,head,target,str(run["id"]),str(run["run_attempt"]),branch)
        require(evidence["review"]["comment_id"]==review["comment_id"],"Review evidence changed; rerun full")
    exact_review(head,branch,target)
    print(json.dumps({"status":"PASS","head":head,"target":target,"run":run["id"],"review":review},indent=2))
    return 0
def outcomes(env,keys):
    for key in keys:
        require(env.get(key)=="success",key+" not successful")
def release_report(data,head,run,attempt):
    require(data.get("candidate_sha")==head and data.get("run_id")==run and data.get("run_attempt")==attempt,"Release diagnostic identity mismatch")
    require(data.get("mode")=="ci" and data.get("status") in ("FAIL","BLOCKED"),"QA did not remain separate from release")
    require(data.get("sections",{}).get("technical")=="PASS","Release diagnostic lacks technical PASS")
    require(data.get("sections",{}).get("manual")=="BLOCKED","Manual release gate not BLOCKED")
def exact_review(head,branch,target):
    require(os.environ.get("GITHUB_REPOSITORY")==REPO,"Unexpected repository")
    prs=gh("-X","GET","repos/"+REPO+"/pulls","-f","state=open","-f","head="+REPO.split("/")[0]+":"+branch,"-f","base="+C)
    matching=[p for p in prs if p["head"]["sha"]==head and p["head"]["repo"]["full_name"]==REPO and p["base"]["sha"]==target]
    require(len(matching)==1,"Exact C integration PR and current base not found")
    number=matching[0]["number"]
    pages=gh("repos/"+REPO+"/issues/"+str(number)+"/comments","--paginate","--slurp")
    result=review_state([c for page in pages for c in page],head)
    result["pr"]=number
    return result
def full_result(head,target,run,attempt,branch,technical,report,review_evidence):
    return {"schema":1,"candidate_sha":head,"target_sha":target,"run_id":run,"run_attempt":attempt,"branch":branch,
        "mode":"QA_REPORT_ONLY","technical":technical,"status":report.status,"findings":report.findings,"review":review_evidence,
        "integration_acceptance":"REVIEW_AND_TECHNICAL_PASS_REQUIRES_INTEGRATOR" if branch!=C and report.status=="PASS" else "BLOCKED: separate exact integration review/acceptance required",
        "delivery":"FORBIDDEN: no APK/AAB upload in C00","release":"BLOCKED: studio rights, actual device and D1/D2/D3 open"}

def full(branch):
    report=qc.Report()
    head=git("rev-parse","HEAD")
    review_evidence=None
    target=None
    technical="BLOCKED"
    run=os.environ.get("GITHUB_RUN_ID")
    attempt=os.environ.get("GITHUB_RUN_ATTEMPT")
    try:
        require(os.environ.get("GITHUB_REF")=="refs/heads/"+branch and full_route(branch,os.environ.get("GITHUB_EVENT_NAME")),"Unexpected C full check route")
        target=scope(branch)["target"]
        outcomes(os.environ,("C_SCOPE","C_SELFTEST","C_RELEASE_REPORT","QC_LOCALIZATION","QC_QA_VOICE","QC_QA_TESTS"))
        if branch==FRAME_BRANCH:
            outcomes(os.environ,("C_FRAME_RECOVERY",))
        outcomes(os.environ,('C_AUDIO_TESTS',))
        rec=audio_registration_at(target)
        audio_test_evidence(qc.load_json(ROOT/'qa-reports/audio-inventory-tests.json'),head,run,attempt,rec)
        if branch==AUDIO_BRANCH:
            outcomes(os.environ,('C_AUDIO_RECOVERY',))
            rr=qc.load_json(ROOT/'qa-reports/audio-source-inverse.json')
            require(rr=={'candidate_sha':head,'base_sha':target,'expected_tree':git('rev-parse',target+'^{tree}'),'actual_tree':git('rev-parse',target+'^{tree}')},'Audio source inverse evidence mismatch')
        qc.ci(ROOT,report)
        plan=qc.policy(ROOT/qc.PLAN,report)
        if plan:
            expected=set(plan["android"])|{"com.velaelina.cards."+x for x in EXTRA_ANDROID}
            unit,android=extra_tests(branch,target,head)
            expected=required_android(expected,android)
            for label in ("unit-online","unit-offline"):
                qc.junit(ROOT/"qa-reports"/label,set(plan["unit"])|unit,report,label+" C")
            for profile in ("default","compact"):
                qc.junit(ROOT/"qa-reports"/profile/"xml",expected,report,profile+" C")
                verify_frame_evidence(ROOT/"qa-reports"/profile/"frame-evidence")
        overlay=ROOT/"qa-reports/voice-library"
        verify(ROOT/"app/src/main/audio_library",overlay,dictionary(ROOT/"docs/localization/MASTER_DICTIONARY.csv"))
        runtime,packed,pending=prepare(library=overlay,qa=True)
        # The independent registered plan and exact overlay verification above
        # establish QA identity, even with no generated clips or pending rights.
        require(runtime["clips"],"Expected nonempty registered QA inventory")
        subprocess.run(["python3","scripts/verify_audio_apk.py","app/build/outputs/apk/debug/app-debug.apk","--qa-library",str(overlay)],cwd=ROOT,check=True)
        try:
            prepare(library=overlay,qa=True,require_licensed=True)
        except ValueError as e:
            require("Release blocked" in str(e),"Unexpected release check failure")
        else: raise ValueError("QA overlay accepted by release gate")
        audio_oracle_evidence(ROOT)
        release_report(qc.load_json(ROOT/"qa-reports/quality-gate.json"),head,run,attempt)
        technical=report.status
        if branch!=C:
            review_evidence=exact_review(head,branch,target)
    except (OSError,ValueError,TypeError,KeyError,AttributeError,subprocess.CalledProcessError) as e:
        report.add("C_EVIDENCE","D042/C00-T04..09","candidate","complete matching evidence",str(e),"Resolve missing or failed evidence; no merge or delivery.","BLOCKED")
    result=full_result(head,target,run,attempt,branch,technical,report,review_evidence)
    out=ROOT/"qa-reports/version-c-gate.json"
    out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,ensure_ascii=False,indent=2))
    return {"PASS":0,"FAIL":1,"BLOCKED":2}[report.status]
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("mode",choices=("scope","full","admission"))
    parser.add_argument("--branch",required=True)
    args=parser.parse_args()
    if args.mode=="full": return full(args.branch)
    if args.mode=="admission": return admission(args.branch)
    out=ROOT/"qa-reports/version-c-scope.json"
    out.parent.mkdir(parents=True,exist_ok=True)
    try:
        data={"status":"PASS",**scope(args.branch)}
    except (OSError,ValueError,KeyError,TypeError,subprocess.CalledProcessError) as e:
        data={"status":"BLOCKED","branch":args.branch,"error":str(e)}
    out.write_text(json.dumps(data,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(data,ensure_ascii=False,indent=2))
    return 0 if data["status"]=="PASS" else 2
if __name__=="__main__":sys.exit(main())
