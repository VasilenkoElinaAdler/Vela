#!/usr/bin/env python3
"""D048 final QA admission: require independent review, exact full test evidence,
native frozen-B red/control measurements, candidate screens and APK identity."""
import csv, hashlib, json, os, re, struct, subprocess, sys
from pathlib import Path
from qa_voice_041 import require

BASE="9147d0a662ac00e6d6b94d7843d54d625fbcd66d"
CASE={f"{i:02d}" for i in range(1,9)}
PLACEMENTS={"l","r"}
RTL={"02","04","06","07"}

def read(path):
    return json.loads(path.read_text())
def rows(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream))
def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def png(path):
    data=path.read_bytes()
    require(len(data)>24 and data[:8]==b"\x89PNG\r\n\x1a\n" and min(struct.unpack(">II",data[16:24]))>0,"Invalid actual PNG: "+str(path))
def verify_baseline(directory,head):
    require((directory/"base-sha.txt").read_text().strip()==BASE,"Wrong immutable B")
    require((directory/"candidate-sha.txt").read_text().strip()==head,"Wrong baseline audit run")
    require((directory/"baseline-run-id.txt").read_text().strip()==os.environ["GITHUB_RUN_ID"],"Wrong baseline workflow run")
    require((directory/"baseline-run-attempt.txt").read_text().strip()==os.environ["GITHUB_RUN_ATTEMPT"],"Wrong baseline workflow attempt")
    subprocess.run(["sha256sum","-c","SHA256SUMS.txt"],cwd=directory,check=True)
    data=rows(directory/"audit.csv")
    require(len(data)==16 and {(r["task"],r["placement"]) for r in data}=={(i,s) for i in CASE for s in PLACEMENTS},"Missing B tasks/placements")
    for r in data:
        expected=str(r["task"] in RTL).lower()
        require(r["expected_rtl"]==expected and r["actual_label_rtl"]=="false" and r["actual_arrow_rtl"]=="false","Unexpected B red/control result")
        png(directory/("baseline-m05-"+r["task"]+"-"+r["placement"]+".png"))
    clock=rows(directory/"baseline-m04-audit.csv")
    require(len(clock)==5 and {r["attempt"] for r in clock}==set("01234"),"Missing five native original M04 attempts")
    for r in clock:
        i=r["attempt"]
        launch=int(r["launch_ns"])
        first,last,ready=(int(r[k]) for k in ("first_visible_ns","last_visible_ns","first_interactive_ns"))
        trace=rows(directory/("baseline-m04-"+i+"-trace.csv"))
        require(len(trace)>=3,"Missing B M04 actual frame samples")
        red=[t for t in trace if t["red"]=="true"]
        final=trace[-1]
        mid=lambda t:(int(t["before_ns"])+int(t["after_ns"]))//2
        require(len(red)>=2 and final["red"]=="false" and final["marker_before"]==final["timing_open_before"]=="true","Missing B M04 visible transition and durable readiness")
        require(launch<=int(trace[0]["before_ns"]) and all(int(t["before_ns"])<=int(t["after_ns"]) for t in trace) and all(int(a["after_ns"])<=int(b["before_ns"]) for a,b in zip(trace,trace[1:])),"Non-monotonic B frame samples")
        require(first==mid(red[0]) and last==mid(red[-1]) and ready==mid(final) and launch<=first<last<ready,"B M04 witnesses do not match trace")
        duration=(ready-first)/1e6
        upper=(int(final["after_ns"])-launch)/1e6
        require(0<duration<=upper<4940 and abs(duration-float(r["duration_ms"]))<.001 and abs(upper-float(r["upper_bound_ms"]))<.001 and r["marker"]==r["timing_open"]=="true","B M04 native timing/ready evidence mismatch")
        for phase in ("first","last-visible","interactive"): png(directory/f"baseline-m04-{i}-{phase}.png")
    single=rows(directory/"baseline-m06-audit.csv")
    require(len(single)==1,"Missing B original M06 proof")
    r=single[0]
    require(int(r["after_index"])==int(r["before_index"])+1 and int(r["after_stars"])==int(r["before_stars"])+1,"B single-stage red not reproduced")
    for name in ("first-question","next-question"):png(directory/f"baseline-m06-{name}.png")
    for klass in ("D048BaselineM04Clock","D048BaselineM06SingleStage"):
        require("OK (1 test)" in (directory/(klass+".txt")).read_text(),"B native instrumentation not successful")
    return {"m05_red":sorted(RTL),"m05_controls":sorted(CASE-RTL),"m04_baseline_attempts":len(clock),"m06_original_single_stage":True}

def main():
    root=Path("qa-reports"); head=os.environ["GITHUB_SHA"]
    require(os.environ["GITHUB_REF"]=="refs/heads/recovery/version-c-from-b","D048 ref required")
    require(subprocess.check_output(["git","rev-parse","HEAD"],text=True).strip()==head,"HEAD mismatch")
    checkpoint=read(root/"recovery-checkpoint.json")
    require(checkpoint["status"]=="PASS" and checkpoint["candidate_sha"]==head and checkpoint["run_id"]==os.environ["GITHUB_RUN_ID"] and checkpoint["run_attempt"]==os.environ["GITHUB_RUN_ATTEMPT"],"Full checkpoint missing or stale")
    review=read(root/"recovery-review.json")["state"]
    require(review["commit_sha"]==head and review["status"]=="completed" and review["has_any_findings"] is False and review["has_unresolved_findings"] is False,"Exact independent review required")
    apk=Path("app/build/outputs/apk/debug/app-debug.apk")
    digest=sha(apk)
    require(Path("apk-sha256.txt").read_text().split()[0]==digest,"Tested APK bytes changed")
    from release_fix_matrix_gate import verify as verify_release_fix_matrix
    result={"d049":verify_release_fix_matrix()}
    for profile in ("default","compact"):
        directory=root/profile
        result[profile]=verify_baseline(directory/"baseline-visual",head)
        for i in CASE:
            for side in PLACEMENTS:
                p=directory/"frame-evidence"/f"c03-es-{i}-{side}.png"
                png(p)
                require(read(p.with_suffix(".json"))["sha256"]==sha(p),"Candidate screenshot differs from checked frame")
        for i in range(5):
            for phase in ("initial","phase-600","phase-1550","phase-2800","phase-3900","phase-4600","interactive"):
                png(directory/"frame-evidence"/f"c04-wall-{i}-{phase}.png")
    # Full registered native and unit suites, real process-death evidence,
    # exact candidate frame checks and QA-only rights were verified by the
    # preceding checkpoint. Production release remains separately blocked.
    data={"status":"PASS","candidate_sha":head,"run_id":os.environ["GITHUB_RUN_ID"],
          "run_attempt":os.environ["GITHUB_RUN_ATTEMPT"],"apk_sha256":digest,"profiles":result,
          "authorization":"D049/D050 technical evidence; QA-only APK authorized after exact D1 and review; not release, D2 or D3"}
    (root/"recovery-d1.json").write_text(json.dumps(data,indent=2)+"\n")
    print(json.dumps(data,indent=2))
if __name__=="__main__":
    main()
