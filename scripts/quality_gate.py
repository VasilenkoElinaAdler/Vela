#!/usr/bin/env python3
"""Decision 039 rev.2, technical level 1. No release authorization.
Read-only checks; actual CI step outcomes come from the workflow, not a candidate input.
"""
from __future__ import annotations
import argparse, csv, hashlib, json, os, re, subprocess, sys
from pathlib import Path
import xml.etree.ElementTree as ET

BASE = "bc614b965b3c6dcf4d5ade0e2a2001fad7b44ccf"
LANGS = ("es", "en", "fr", "ru")
RES = "app/src/main/res"
PACKAGE = "app/src/main/java/com/velaelina/cards"
AUDIO = "app/src/main/audio_library"
DICTIONARY = "docs/localization/MASTER_DICTIONARY.csv"
PLAN = "docs/quality/test-plan-039.json"
REQUIRED_STEPS = ("selftest", "isolation", "curriculum", "audio", "geometry", "online",
                  "offline", "apk", "default", "compact")
SCOPE = frozenset(("AGENTS.md", "DEVELOPMENT_PROTOCOL.md", "docs/PROJECT_CONTRACT.md",
                   "docs/QA_GATE.md", "docs/ACCEPTANCE_MATRIX.csv", "docs/STATUS.md",
                   "docs/QUALITY_GATE_IMPLEMENTATION.md", PLAN, "scripts/quality_gate.py",
                   "scripts/test_quality_gate.py", ".github/workflows/android.yml"))
class Report:
    def __init__(self): self.findings = []
    def add(self, check, requirement, location, expected, actual, remedy, status="FAIL"):
        self.findings.append(dict(check=check, requirement=requirement, location=str(location),
            expected=expected, actual=actual, next_action=remedy, status=status))
    @property
    def status(self):
        return "FAIL" if any(x["status"]=="FAIL" for x in self.findings) else "BLOCKED" if self.findings else "PASS"

def sha(p):
    with p.open("rb") as f: return hashlib.file_digest(f, "sha256").hexdigest()

def load_json(p):
    def unique(items):
        d = {}
        for k, v in items:
            if k in d: raise ValueError("duplicate key: "+k)
            d[k] = v
        return d
    return json.loads(p.read_text(encoding="utf-8"), object_pairs_hook=unique)

def audit(root, r):
    p = root / RES / "values/strings.xml"
    try:
        values = {e.get("name"): e.text or "" for e in ET.parse(p).getroot().findall("string")}
        for k, expected in {"app_name":"Elina Sailing Coach", "title":"Elina Sailing Coach", "regata_locked":"Regata"}.items():
            if values.get(k) != expected:
                r.add("SOURCE_NAME", "LG-08/LG-09/LG-10", f"{p}:{k}", expected, values.get(k), "Reconcile with Decision 038/039.")
    except (OSError, ET.ParseError) as e:
        r.add("SOURCE_READ", "QC-05", p, "readable XML", str(e), "Restore source.", "BLOCKED")
    rules = {
        "TrainingLesson.kt": (r'\baudio\.(?:canPlayVoice|playVoice|playFeedbackThenVoice|playVoiceSequence)\([^\n]*?"es"', "SOURCE_FIXED_LOCALE", "LG-T04", "attempt locale"),
        "M03Field.kt": (r'contentDescription\s*=\s*"Barco\b', "SOURCE_TALKBACK", "LG-T06", "localized description"),
        "MainActivity.kt": (r'Text\(stringResource\(R\.string\.draft\)', "SOURCE_DRAFT_LABEL", "LG-08/LG-10", "no obsolete HOME disclaimer"),
    }
    for name, (pattern, code, req, expected) in rules.items():
        p = root / PACKAGE / name
        try:
            for i, line in enumerate(p.read_text(encoding="utf-8").splitlines(), 1):
                if not line.lstrip().startswith("//") and re.search(pattern, line):
                    r.add(code, req, f"{p}:{i}", expected, line.strip(), "Reproduce and add regression before authorized fix.")
        except OSError as e:
            r.add("SOURCE_READ", "QC-05", p, "readable source", str(e), "Check checkout.", "BLOCKED")

def dictionary(root, r):
    p = root / DICTIONARY
    rows = {}
    try:
        with p.open(encoding="utf-8-sig", newline="") as f:
            rd = csv.DictReader(f)
            required = {"resource_id","kind","status","source","voice_id",*LANGS}
            if not rd.fieldnames or not required.issubset(rd.fieldnames) or len(rd.fieldnames)!=len(set(rd.fieldnames)):
                raise ValueError("required unique columns: "+str(sorted(required)))
            for n,row in enumerate(rd,2):
                k = row["resource_id"]
                if None in row or any(v is None for v in row.values()) or not re.fullmatch(r"[a-z][a-z0-9_]*", k) or k in rows:
                    raise ValueError(f"invalid or duplicate row {n}")
                if row["kind"] not in ("text","voice"): raise ValueError(f"unsupported row kind {n}")
                if row["status"]!="approved" or not row["source"].strip():
                    r.add("DICT_APPROVAL","LG-T01/QC-08",f"{p}:{n}","approved source",row["status"],"Obtain owner approval.","BLOCKED")
                for lang in LANGS:
                    if not row[lang].strip():
                        r.add("DICT_MISSING","LG-T03",f"{p}:{n}:{lang}","translation","empty","Complete approved translation.")
                if row["kind"]=="voice" and not row["voice_id"]: raise ValueError(f"missing voice ID {n}")
                rows[k]=row
        if not any(x["kind"]=="text" for x in rows.values()) or not any(x["voice_id"] for x in rows.values()):
            raise ValueError("text and voice coverage required")
        return rows
    except (OSError, ValueError, UnicodeError, csv.Error) as e:
        r.add("DICT_READ","QC-05/QC-08",p,"approved canonical dictionary",str(e),"Supply approved inventory, not fixtures.","BLOCKED")
        return None

def resources(root, rows, r):
    if rows is None: return
    expected={k:v for k,v in rows.items() if v["kind"]=="text"}
    allowed={"values","values-en","values-fr","values-ru"}
    for lang in LANGS:
        d=root/RES/("values" if lang=="es" else "values-"+lang)
        actual={}
        for p in sorted(d.glob("*.xml")):
            try:
                for e in ET.parse(p).getroot():
                    if e.tag in ("plurals","string-array","array") or (e.tag=="item" and e.get("type")=="string"):
                        r.add("RESOURCE_UNSUPPORTED","QC-05",p,"supported resource",e.tag,"Extend validator.","BLOCKED")
                    if e.tag!="string": continue
                    k=e.get("name")
                    if not k or k in actual or len(e):
                        r.add("RESOURCE_FORMAT","LG-T01",p,"unique plain string",k,"Review duplicate/styled resources.")
                    else: actual[k]=(e.text or "",p)
            except (OSError,ET.ParseError) as e:
                r.add("RESOURCE_READ","QC-05",p,"valid XML",str(e),"Repair XML.")
        for k,row in expected.items():
            val=actual.get(k)
            if val is None or val[0]!=row[lang]:
                r.add("RESOURCE_MISSING" if val is None else "RESOURCE_MISMATCH","LG-T01/LG-T03",f"{d}:{k}",row[lang],None if val is None else val[0],"Use approved value; no fallback.")
        for k in actual.keys()-expected.keys():
            r.add("RESOURCE_UNREGISTERED","LG-14",f"{actual[k][1]}:{k}","approved entry",actual[k][0],"Classify or approve resource.")
    for d in (root/RES).glob("values-*"):
        if d.name in allowed: continue
        for p in d.glob("*.xml"):
            try:
                if any(e.tag in ("string","plurals","string-array","array") or (e.tag=="item" and e.get("type")=="string") for e in ET.parse(p).getroot()):
                    r.add("RESOURCE_OVERRIDE","LG-T03/QC-05",p,"audited qualifier","additional string resource","Extend qualifier coverage.","BLOCKED")
            except (OSError,ET.ParseError) as e:
                r.add("RESOURCE_READ","QC-05",p,"valid XML",str(e),"Repair XML.")

def audio(root, rows, r):
    p=root/AUDIO/"audio_manifest.json"
    try:
        m=load_json(p); active=m["active_languages"]; voices=m["voices"]; clips=m["clips"]; events=m["events"]
        if not isinstance(active,list) or sorted(active)!=sorted(LANGS):
            r.add("AUDIO_LOCALES","LG-07",p,list(LANGS),active,"Do not activate incomplete locales.","BLOCKED")
        wanted={x["voice_id"] for x in rows.values() if x["voice_id"]} if rows is not None else set()
        selected=set()
        for lang in LANGS:
            mapping=voices.get(lang,{})
            for term in sorted(wanted|set(mapping)):
                clip_id=mapping.get(term)
                if not isinstance(clip_id,str) or not clip_id.startswith("voice."+lang+".") or clip_id not in clips:
                    r.add("AUDIO_ROUTE","LG-T04",f"{p}:{lang}:{term}","matching locale voice ID",clip_id,"Correct route and verify playback.")
                    continue
                selected.add(clip_id)
                if clips[clip_id].get("category")!="voice":
                    r.add("AUDIO_CATEGORY","LG-T04",clip_id,"voice",clips[clip_id].get("category"),"Correct clip category.")
                if rows is not None and term not in wanted:
                    r.add("AUDIO_UNREGISTERED","LG-14",f"{lang}:{term}","approved voice ID",term,"Reconcile dictionary.")
        for event,clip_id in events.items():
            if clip_id is None: continue
            if clip_id not in clips or clips[clip_id].get("category")=="voice":
                r.add("AUDIO_EVENT","LG-T05",event,"language-neutral effect",clip_id,"Do not route speech as effect.")
            if clip_id in clips: selected.add(clip_id)
        for k in sorted(selected):
            c=clips[k]
            if c.get("license",{}).get("status")!="verified":
                r.add("AUDIO_RIGHTS","AUD07/QC-10",k,"verified rights",c.get("license",{}).get("status"),"Provide rights evidence; separately authorized QA exception requires trusted adapter.","BLOCKED")
            src=c.get("source",{})
            if "file" not in src:
                r.add("AUDIO_SOURCE","QC-05",k,"file-based source",src,"Review legacy archive through existing validator.","BLOCKED"); continue
            f=(root/AUDIO/src["file"]).resolve()
            if (root/AUDIO).resolve() not in f.parents or not f.is_file() or sha(f)!=src.get("sha256"):
                r.add("AUDIO_HASH","AUD07/QC-14",k,src.get("sha256"),"missing, unsafe or changed","Restore intended bytes.")
    except (OSError,ValueError,TypeError,KeyError,AttributeError) as e:
        r.add("AUDIO_READ","QC-05",p,"valid manifest",str(e),"Repair manifest.","BLOCKED")

def junit(directory, expected, r, label):
    seen=set()
    files=sorted(directory.rglob("TEST-*.xml"))
    if not files or not expected:
        r.add("JUNIT_MISSING","QC-05",directory,"nonempty reports and fixed test plan","missing","Run mandatory tests.","BLOCKED")
        return
    for p in files:
        try:
            x=ET.parse(p).getroot()
            if x.tag not in ("testsuite","testsuites"): raise ValueError("not a JUnit report")
            cases=list(x.iter("testcase"))
            if not cases: raise ValueError("no testcases")
            for suite in x.iter("testsuite"):
                if any(int(suite.get(k,"0")) for k in ("failures","errors","skipped","disabled")) or int(suite.get("tests","-1"))!=len(list(suite.iter("testcase"))):
                    r.add("JUNIT_SUMMARY","QC-05",p,"complete passing suite",suite.attrib,"Inspect report.")
            for c in cases:
                n=c.get("classname","")+"."+c.get("name","")
                if not c.get("classname") or not c.get("name") or n in seen:
                    r.add("JUNIT_ID","QC-05",p,"unique named test",n,"Repair report.")
                seen.add(n)
                for tag in ("failure","error","skipped"):
                    detail=c.find(tag)
                    if detail is not None:
                        r.add("JUNIT_NONPASS","QC-05",f"{label}:{n}","PASS",{"status":tag,"message":detail.get("message"),"trace":(detail.text or "")[:3000]},"Reproduce and fix before rerun.")
        except (OSError,ET.ParseError,ValueError) as e:
            r.add("JUNIT_INVALID","QC-05",p,"valid complete JUnit",str(e),"Collect actual reports.","BLOCKED")
    for n in sorted(set(expected)-seen):
        r.add("JUNIT_MISSING_TEST","QC-05",label,n,"missing","Run the specified mandatory test.")

def steps(outcomes,r):
    for k in REQUIRED_STEPS:
        if outcomes.get(k)!="success":
            r.add("STEP_NONPASS","QC-05",k,"success",outcomes.get(k,"NOT RUN"),"Inspect CI logs; do not skip.","FAIL" if outcomes.get(k)=="failure" else "BLOCKED")

def artifact(apk, checksum, r):
    try:
        actual=sha(apk)
        fields=checksum.read_text(encoding="utf-8").strip().split()
        if len(fields)!=2 or not re.fullmatch(r"[0-9a-f]{64}",fields[0]) or fields[0]!=actual or fields[1]!=str(apk):
            r.add("ARTIFACT_CHANGED","QC-14/LG-T15",apk,fields,actual,"Use exact pre-Android-tested bytes.")
    except (OSError,ValueError) as e:
        r.add("ARTIFACT_MISSING","QC-14",apk,"APK and prior checksum",str(e),"Restore candidate evidence.","BLOCKED")

def scope(changes,r):
    for p in sorted(set(changes)-SCOPE):
        r.add("SCOPE_CHANGE","QC-08/LG-12",p,"authorized technical file",p,"Remove out-of-scope change.")

def git(root,*args):
    return subprocess.check_output(["git","-C",str(root),*args],text=True).strip()

def ci(root,r):
    # Fixed paths, no user-supplied evidence or success flags. Workflow passes
    # actual steps.*.outcome values. Authentication still depends on protection/review.
    try:
        head=git(root,"rev-parse","HEAD")
        if head!=os.environ.get("GITHUB_SHA") or not os.environ.get("GITHUB_RUN_ID") or not os.environ.get("GITHUB_RUN_ATTEMPT"):
            r.add("CI_ID","QC-14","checkout","matching SHA/run/attempt",head,"Collect actual CI evidence.")
        if os.environ.get("GITHUB_REF")=="refs/heads/qa/quality-control-039":
            scope(git(root,"diff","--name-only",BASE,head).splitlines(),r)
        plan=load_json(root/PLAN)
        if plan.get("source_sha")!=BASE: raise ValueError("unexpected test-plan baseline")
        for label,key,d in (("unit-online","unit","qa-reports/unit-online"),("unit-offline","unit","qa-reports/unit-offline"),("default","android","qa-reports/default/xml"),("compact","android","qa-reports/compact/xml")):
            ids=plan[key]
            if not isinstance(ids,list) or not ids or len(ids)!=len(set(ids)): raise ValueError("invalid test plan "+key)
            junit(root/d,ids,r,label)
        steps({k:os.environ.get("QC_"+k.upper()) for k in REQUIRED_STEPS},r)
        apk=root/"app/build/outputs/apk/debug/app-debug.apk"
        checksum=root/"apk-sha256.txt"
        # CI writes a repository-relative path; validate it independently of cwd.
        try:
            fields=checksum.read_text().strip().split()
            if len(fields)!=2 or fields[1]!="app/build/outputs/apk/debug/app-debug.apk" or fields[0]!=sha(apk):
                r.add("ARTIFACT_CHANGED","QC-14",apk,fields,sha(apk),"No post-test rebuild.")
        except OSError as e:
            r.add("ARTIFACT_MISSING","QC-14",apk,"pre-test checksum and actual APK",str(e),"Collect actual evidence.","BLOCKED")
        lint=root/"app/build/reports/lint-results-debug.xml"
        for path in (lint,root/"apk-certificate.txt",root/"apk-permissions.txt",root/"audio-package-report.txt"):
            if not path.is_file() or path.stat().st_size==0:
                r.add("EVIDENCE_MISSING","QC-05",path,"nonempty report","missing","Collect original reports.","BLOCKED")
        if lint.is_file():
            if any(e.get("severity") in ("Fatal","Error") for e in ET.parse(lint).getroot().iter("issue")):
                r.add("LINT_ERROR","QC-05",lint,"no errors","fatal/error","Fix lint diagnostics.")
    except (OSError,ValueError,KeyError,TypeError,ET.ParseError,subprocess.CalledProcessError) as e:
        r.add("CI_READ","QC-05","CI","complete evidence",str(e),"Repair evidence intake.","BLOCKED")

def main(argv=None):
    p=argparse.ArgumentParser()
    p.add_argument("mode",choices=("audit","localization","ci"));p.add_argument("--root",type=Path,default=Path("."));p.add_argument("--out",type=Path,required=True)
    a=p.parse_args(argv); root=a.root.resolve(); r=Report()
    audit(root,r)
    if a.mode!="audit":
        rows=dictionary(root,r);resources(root,rows,r);audio(root,rows,r)
    if a.mode=="ci": ci(root,r)
    report=dict(schema=1,mode=a.mode,status=r.status,candidate_sha=os.environ.get("GITHUB_SHA"),run_id=os.environ.get("GITHUB_RUN_ID"),run_attempt=os.environ.get("GITHUB_RUN_ATTEMPT"),findings=r.findings,
        limitations=["first-level targeted checks, not complete Android localization proof","independent review, branch protection, manual UX/audio/TalkBack and D1/D2/D3 not established"])
    a.out.parent.mkdir(parents=True,exist_ok=True)
    a.out.write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(report,ensure_ascii=False,indent=2))
    return {"PASS":0,"FAIL":1,"BLOCKED":2}[r.status]

if __name__=="__main__": sys.exit(main())
