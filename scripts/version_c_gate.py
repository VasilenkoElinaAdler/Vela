#!/usr/bin/env python3
"""Decision 042: report-only C technical/independent review evidence.
No APK upload, release permit or branch-protection claim."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import quality_gate as qc
from qa_gate_041 import EXTRA_ANDROID, review_state, gh
from qa_voice_041 import dictionary, verify
from prepare_audio_assets import prepare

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
C00_PATHS=frozenset((
    "AGENTS.md","DEVELOPMENT_PROTOCOL.md","docs/DECISIONS.md","docs/STATUS.md",
    "docs/QA_GATE.md","docs/ACCEPTANCE_MATRIX.csv","docs/VERSION_C_CONTROL.md",
    SCOPES,"scripts/version_c_gate.py","scripts/test_version_c_gate.py",
    ".github/workflows/version-c.yml",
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
    require(not (set(paths)&(C00_PATHS-{"docs/ACCEPTANCE_MATRIX.csv"})),"Reserved control path")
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
        base,_=package_scope(record)
        require(base==current,"Register authorization against exact current C HEAD")
        require(isinstance(old,dict),"Invalid previous package record")
        if old.get("authorized") is True:
            require(type(old.get("revision")) is int and record["revision"]>old["revision"],
                    "Changed authorization requires a new scope revision")
        require(set(record)=={"authorized","revision","decision","base_sha","paths"},
                "Unexpected authorization fields")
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
    elif branch in PACKAGES:
        require(ancestor(c_head,head),"Package must incorporate current C before review")
        # Never accept authorization supplied only by the candidate itself.
        manifest=json.loads(git("show",c_head+":"+SCOPES))
        base,allowed=package_scope(manifest["packages"].get(PACKAGES[branch]))
        require(ancestor(base,c_head),"Approved scope base not in C history")
        paths=git("diff","--name-only","--no-renames",c_head,head).splitlines()
        check_paths(paths,allowed)
    else:
        raise ValueError("Unexpected branch: "+branch)
    return {"head":head,"target":c_head,"branch":branch,"paths":paths}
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
def full(branch):
    report=qc.Report()
    head=git("rev-parse","HEAD")
    review_evidence=None
    technical="BLOCKED"
    run=os.environ.get("GITHUB_RUN_ID")
    attempt=os.environ.get("GITHUB_RUN_ATTEMPT")
    try:
        require(os.environ.get("GITHUB_REF")=="refs/heads/"+branch and branch in (FOUNDATION,C) and os.environ.get("GITHUB_EVENT_NAME")=="push","Unexpected C full check route")
        target=scope(branch)["target"]
        outcomes(os.environ,("C_SCOPE","C_SELFTEST","C_RELEASE_REPORT","QC_LOCALIZATION","QC_QA_VOICE","QC_QA_TESTS"))
        qc.ci(ROOT,report)
        plan=qc.policy(ROOT/qc.PLAN,report)
        if plan:
            expected=set(plan["android"])|{"com.velaelina.cards."+x for x in EXTRA_ANDROID}
            require(len(expected)==57,"Mandatory CI75 Android plan mismatch")
            for profile in ("default","compact"):
                qc.junit(ROOT/"qa-reports"/profile/"xml",expected,report,profile+" CI75")
        overlay=ROOT/"qa-reports/voice-library"
        verify(ROOT/"app/src/main/audio_library",overlay,dictionary(ROOT/"docs/localization/MASTER_DICTIONARY.csv"))
        runtime,packed,pending=prepare(library=overlay,qa=True)
        require(len(runtime["clips"])==119 and len(pending)>0,"Expected QA-only pack with release rights open")
        subprocess.run(["python3","scripts/verify_audio_apk.py","app/build/outputs/apk/debug/app-debug.apk","--qa-library",str(overlay)],cwd=ROOT,check=True)
        try:
            prepare(library=overlay,qa=True,require_licensed=True)
        except ValueError as e:
            require("Release blocked" in str(e),"Unexpected release check failure")
        else: raise ValueError("QA overlay accepted by release gate")
        release_report(qc.load_json(ROOT/"qa-reports/quality-gate.json"),head,run,attempt)
        technical=report.status
        if branch==FOUNDATION:
            review_evidence=exact_review(head,branch,target)
    except (OSError,ValueError,TypeError,KeyError,AttributeError,subprocess.CalledProcessError) as e:
        report.add("C_EVIDENCE","D042/C00-T04..09","candidate","complete matching evidence",str(e),"Resolve missing or failed evidence; no merge or delivery.","BLOCKED")
    result={"schema":1,"candidate_sha":head,"run_id":run,"run_attempt":attempt,"branch":branch,
        "mode":"QA_REPORT_ONLY","technical":technical,"status":report.status,"findings":report.findings,"review":review_evidence,
        "integration_acceptance":"C00_REVIEW_AND_TECHNICAL_PASS_REQUIRES_INTEGRATOR" if branch==FOUNDATION and report.status=="PASS" else "BLOCKED: separate exact integration review/acceptance required",
        "delivery":"FORBIDDEN: no APK/AAB upload in C00","release":"BLOCKED: studio rights, actual device and D1/D2/D3 open"}
    out=ROOT/"qa-reports/version-c-gate.json"
    out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,ensure_ascii=False,indent=2))
    return {"PASS":0,"FAIL":1,"BLOCKED":2}[report.status]
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("mode",choices=("scope","full"))
    parser.add_argument("--branch",required=True)
    args=parser.parse_args()
    if args.mode=="full": return full(args.branch)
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
