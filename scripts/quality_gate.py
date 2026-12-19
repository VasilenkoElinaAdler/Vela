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
PLAN_BLOB = "fad83fc880534c08d614c4af51d9f2d42019413c"
REQUIRED_STEPS = ("selftest", "isolation", "curriculum", "audio", "geometry", "online",
                  "offline", "apk", "signing", "default", "compact")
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
        values = {}
        for e in ET.parse(p).getroot().findall("string"):
            k=e.get("name")
            if not k or k in values:
                r.add("SOURCE_DUPLICATE","LG-T01",p,"unique string IDs",k,"Fix duplicated or missing ID.")
            values[k]=e.text or ""
        for k, expected in {"app_name":"Elina Sailing Coach", "title":"Elina Sailing Coach", "regata_locked":"Regata"}.items():
            if (k == "app_name" or k in values) and values.get(k) != expected:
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

def decoded_resource(text):
    return (text or "").replace(r"\n","\n").replace(r"\'","'").replace(r'\"','"')

def resources(root, rows, r, *, localization=None):
    if rows is None: return
    fixture_localization=localization is not None
    if localization is None:
        try:
            import audio_inventory as ai
            data,pb,_,_,_=ai.registered_inputs(root)
            approved, _=ai.parse_dictionary(data,ai.strict_json(pb)['dictionary_sha256'])
            if rows!=approved: raise ValueError('Dictionary rows differ from registered input')
            localization=ai.strict_json(pb)['localization']
            ai.validate_xml(approved,ai.strict_json(pb),ai.actual_xml(root))
        except (OSError,ValueError,TypeError,KeyError,AttributeError,ET.ParseError) as e:
            r.add('RESOURCE_REGISTRATION','LG-T01/QC-08',root,'approved exact localization',str(e),'Register approved data and restore exact XML.')
            return
    reference_only=set(localization['reference_only']);aliases=localization['aliases'];layouts=localization['layouts']
    expected={}
    for k,v in rows.items():
        if fixture_localization and v["kind"]!="text": continue
        reference=v.get("runtime_use","").startswith("reference_only")
        if reference and k in reference_only and v.get("visibility")=="reference":
            continue
        if reference:
            r.add("RESOURCE_REFERENCE","LG-T01/QC-08",k,"approved reference-only ID and visibility",v.get("runtime_use"),"Reconcile dictionary classification.")
        expected[k]=v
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
                    else: actual[k]=(decoded_resource(e.text),p)
            except (OSError,ET.ParseError) as e:
                r.add("RESOURCE_READ","QC-05",p,"valid XML",str(e),"Repair XML.")
        values={k:row[lang] for k,row in expected.items()}
        # Aliases/layouts are allowed only for explicitly approved canonical keys.
        # The Decision 040 parity step independently requires the complete runtime set.
        for alias,parts in aliases.items():
            if parts and all(key in values for key in parts) and alias in actual:
                values[alias]="\n".join(values[key] for key in parts)
        layout_keys={alias:k for alias,k in layouts.items() if k in values and alias in actual}
        for alias,key in layout_keys.items(): values[alias]=values[key]
        for k,value in values.items():
            val=actual.get(k)
            comparable=None if val is None else val[0]
            if comparable is not None and k in layout_keys: comparable=comparable.replace("\n"," ")
            if comparable!=value:
                r.add("RESOURCE_MISSING" if val is None else "RESOURCE_MISMATCH","LG-T01/LG-T03",f"{d}:{k}",value,None if val is None else val[0],"Use approved value; no fallback.")
        for k in actual.keys()-values.keys():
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
        m=load_json(p)
        active=m["active_languages"]; voices=m["voices"]; clips=m["clips"]; events=m["events"]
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
                from prepare_audio_assets import read_clip
                try: read_clip(c,k,root/AUDIO,root/'app/src/main/assets')
                except (OSError,ValueError,KeyError) as e:
                    r.add("AUDIO_HASH","AUD07/QC-14",k,src.get("sha256"),str(e),"Restore intended bytes.")
                continue
            f=(root/AUDIO/src["file"]).resolve()
            if (root/AUDIO).resolve() not in f.parents or not f.is_file() or sha(f)!=src.get("sha256"):
                r.add("AUDIO_HASH","AUD07/QC-14",k,src.get("sha256"),"missing, unsafe or changed","Restore intended bytes.")
    except (OSError,ValueError,TypeError,KeyError,AttributeError) as e:
        r.add("AUDIO_READ","QC-05",p,"valid manifest",str(e),"Repair manifest.","BLOCKED")

def registered_audio(root,r):
    p=root/AUDIO/"audio_manifest.json"
    try:
        import audio_inventory as ai
        m=ai.strict_json(p.read_bytes())
        preview=ai.registered_plan(root,m,'preview')
        ai.build(preview,m,root/AUDIO,root/'app/src/main/assets')
        release=ai.registered_plan(root,m,'release')
        ai.build(release,m,root/AUDIO,root/'app/src/main/assets')
    except (OSError,ValueError,TypeError,KeyError,AttributeError,ET.ParseError) as e:
        r.add('AUDIO_REGISTRATION','LG-T04/AUD07/QC-10',p,'registered release inventory and exact original bytes',str(e),'Restore approved inventory and provide rights evidence.','BLOCKED')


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

def artifact(apk, checksum, r, recorded_path=None):
    try:
        actual=sha(apk)
        fields=checksum.read_text(encoding="utf-8").strip().split()
        if len(fields)!=2 or not re.fullmatch(r"[0-9a-f]{64}",fields[0]) or fields[0]!=actual or fields[1]!=(recorded_path if recorded_path is not None else str(apk)):
            r.add("ARTIFACT_CHANGED","QC-14/LG-T15",apk,fields,actual,"Use exact pre-Android-tested bytes.")
    except (OSError,ValueError) as e:
        r.add("ARTIFACT_MISSING","QC-14",apk,"APK and prior checksum",str(e),"Restore candidate evidence.","BLOCKED")

def scope(changes,r):
    for p in sorted(set(changes)-SCOPE):
        r.add("SCOPE_CHANGE","QC-08/LG-12",p,"authorized technical file",p,"Remove out-of-scope change.")

def git(root,*args):
    return subprocess.check_output(["git","-C",str(root),*args],text=True).strip()

def context_check(head,env,r):
    expected={"sha":head,"actions":"true","run_id":"positive integer","run_attempt":"positive integer"}
    actual={"sha":env.get("GITHUB_SHA"),"actions":env.get("GITHUB_ACTIONS"),"run_id":env.get("GITHUB_RUN_ID"),"run_attempt":env.get("GITHUB_RUN_ATTEMPT")}
    if not re.fullmatch(r"[0-9a-f]{40}",head) or actual["sha"]!=head or actual["actions"]!="true" or any(not re.fullmatch(r"[1-9][0-9]*",str(actual[k])) for k in ("run_id","run_attempt")):
        r.add("CI_ID","QC-14","checkout",expected,actual,"Collect actual CI evidence on matching candidate.")

def policy(path,r):
    data=path.read_bytes()
    blob=hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest()
    if blob!=PLAN_BLOB:
        r.add("POLICY_CHANGED","QC-08/QC-12",path,PLAN_BLOB,blob,"Restore frozen baseline plan; intentional updates require separate review.")
        return None
    plan=load_json(path)
    if plan.get("source_sha")!=BASE or any(not isinstance(plan.get(k),list) or len(plan[k])!=n or len(set(plan[k]))!=n for k,n in (("unit",56),("android",43))):
        r.add("POLICY_INVALID","QC-05/QC-08",path,"56 baseline unit and 43 Android test IDs",plan,"Restore fixed plan.")
        return None
    return plan

def human_gate(r):
    # No trusted independent-review/device evidence adapter has been authorized
    # or established in this first technical level. A CI PASS is never a QA permit.
    r.add("REVIEW_EVIDENCE","QC-07/LG-T14","independent review","independent approval for exact candidate","not established","Independent review + trusted approval adapter required.","BLOCKED")
    r.add("DEVICE_EVIDENCE","LG-T06/LG-T09/QA-03","real Android device","verified UI, audio and TalkBack evidence","not established","Complete separate real-device verification.","BLOCKED")

def ci(root,r):
    # Fixed paths, no user-supplied evidence or success flags. Workflow passes
    # actual steps.*.outcome values. Authentication still depends on protection/review.
    try:
        head=git(root,"rev-parse","HEAD")
        context_check(head,os.environ,r)
        if os.environ.get("GITHUB_REF")=="refs/heads/qa/quality-control-039":
            scope(git(root,"diff","--name-only",BASE,head).splitlines(),r)
        plan=policy(root/PLAN,r)
        if plan is not None:
            for label,key,d in (("unit-online","unit","qa-reports/unit-online"),("unit-offline","unit","qa-reports/unit-offline"),("default","android","qa-reports/default/xml"),("compact","android","qa-reports/compact/xml")):
                junit(root/d,plan[key],r,label)
        steps({k:os.environ.get("QC_"+k.upper()) for k in REQUIRED_STEPS},r)
        apk=root/"app/build/outputs/apk/debug/app-debug.apk"
        checksum=root/"apk-sha256.txt"
        artifact(apk,checksum,r,"app/build/outputs/apk/debug/app-debug.apk")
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
        rows=dictionary(root,r);resources(root,rows,r);audio(root,rows,r);registered_audio(root,r)
    sections={"localization":r.status}
    evidence={}
    if a.mode=="ci":
        technical=Report(); ci(root,technical)
        sections["technical"]=technical.status; r.findings.extend(technical.findings)
        manual=Report(); human_gate(manual)
        sections["manual"]=manual.status; r.findings.extend(manual.findings)
        paths=[root/PLAN, root/"apk-sha256.txt", root/"apk-certificate.txt",root/"apk-permissions.txt",
               root/"audio-package-report.txt",root/"update-compatibility.txt",root/"app/build/reports/lint-results-debug.xml"]
        for d in ("unit-online","unit-offline","default/xml","compact/xml"):
            paths.extend(sorted((root/"qa-reports"/d).rglob("TEST-*.xml")))
        try:
            evidence={str(p.relative_to(root)):{"sha256":sha(p),"bytes":p.stat().st_size} for p in paths if p.is_file()}
        except OSError as e:
            r.add("EVIDENCE_HASH","QC-14","CI","readable evidence",str(e),"Restore evidence.","BLOCKED")
    report=dict(schema=1,mode=a.mode,status=r.status,sections=sections,evidence=evidence,candidate_sha=os.environ.get("GITHUB_SHA"),run_id=os.environ.get("GITHUB_RUN_ID"),run_attempt=os.environ.get("GITHUB_RUN_ATTEMPT"),findings=r.findings,
        limitations=["first-level targeted checks, not complete Android localization proof","independent review, branch protection, manual UX/audio/TalkBack and D1/D2/D3 not established"])
    a.out.parent.mkdir(parents=True,exist_ok=True)
    a.out.write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(report,ensure_ascii=False,indent=2))
    return {"PASS":0,"FAIL":1,"BLOCKED":2}[r.status]

if __name__=="__main__": sys.exit(main())
