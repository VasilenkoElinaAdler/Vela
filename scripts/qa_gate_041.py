#!/usr/bin/env python3
"""Internal QA-only evidence adapter for Decision 041. Does not grant release acceptance."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import quality_gate as qc
from qa_voice_041 import dictionary, verify, require
from prepare_audio_assets import prepare

ROOT=Path(__file__).resolve().parents[1]
BASES=("c6b191805d8f48239d1c0c72734aec0bb79aa1b4","ee2e82b034b1f298339de805224471a3165ecb92","4b2532f18f7c2fce9fce965af8aac3d7ccdb2568")
REF="refs/heads/qa/vela-b-041"
EXTRA_ANDROID=[
    "LocaleHomeTest.A09_dialogs_follow_the_explicit_app_language",
    "LocaleHomeTest.four_explicit_languages_on_home_and_catalogue",
    "LocaleMissionUiTest.A08_RU_locked_M07_prerequisite_is_complete_and_fits",
    "LocaleMissionUiTest.A08_long_M05_course_captions_fit_in_EN_and_FR",
    "LocaleMissionUiTest.EN_all_seven_screens_fit","LocaleMissionUiTest.ES_all_seven_screens_fit",
    "LocaleMissionUiTest.FR_all_seven_screens_fit","LocaleMissionUiTest.RU_all_seven_screens_fit",
    "LocaleStorageTest.ES_legacy43_does_not_transfer_to_other_languages",
    "LocaleStorageTest.attempts_and_losses_remain_independent_after_reopen",
    "LocaleStorageTest.explicit_resource_locale_m06_has_approved_questions_and_answers",
    "LocaleStorageTest.new_language_win_unlocks_globally_without_crediting_ES",
    "MissionAssetTest.QAV01_allFourLanguagesHaveAll29StableVoiceIds",
    "AudioSettingsTest.QAV03_fourLanguageSequencesPlayAndCancelWithoutFallback",
]
def review_state(comments, head):
    candidates=[]
    for c in comments:
        u=c.get("user",{})
        if u.get("id")!=199175422 or u.get("login")!="chatgpt-codex-connector[bot]": continue
        match=re.search(r"<!-- codex-review-state:v1 (\{[^\n]*\}) -->",c.get("body",""))
        if match:
            candidates.append((c.get("updated_at",""),c["id"],json.loads(match.group(1)).get("code_review",{})))
    require(bool(candidates),"Independent Codex review missing")
    _,cid,state=max(candidates,key=lambda x:(x[0],x[1]))
    require(state.get("commit_sha")==head and state.get("status")=="completed" and state.get("has_any_findings") is False and state.get("has_unresolved_findings") is False,"Independent review not clean on exact SHA")
    return {"comment_id":cid,"state":state}

def gh(*args):
    return json.loads(subprocess.check_output(["gh","api",*args],text=True))
def review(head):
    repo=os.environ["GITHUB_REPOSITORY"]
    require(repo=="VasilenkoElinaAdler/Vela","Unexpected repository")
    prs=gh("-X","GET","repos/"+repo+"/pulls","-f","state=open","-f","head="+repo.split("/")[0]+":qa/vela-b-041","-f","base=development/version-b")
    matching=[p for p in prs if p["head"]["sha"]==head and p["head"]["repo"]["full_name"]==repo and p["base"]["sha"]==BASES[0]]
    require(len(matching)==1,"Exact integration PR/base not found")
    number=matching[0]["number"]
    pages=gh("repos/"+repo+"/issues/"+str(number)+"/comments","--paginate","--slurp")
    comments=[c for page in pages for c in page]
    result=review_state(comments,head)
    result["pr"]=number
    return result

def main():
    report=qc.Report(); head=qc.git(ROOT,"rev-parse","HEAD"); review_evidence=None
    try:
        require(os.environ.get("GITHUB_REF")==REF and os.environ.get("GITHUB_EVENT_NAME") in ("push","workflow_dispatch"),"QA-only ref/event required")
        for base in BASES:
            subprocess.run(["git","merge-base","--is-ancestor",base,head],cwd=ROOT,check=True)
        for k in ("QC_LOCALIZATION","QC_QA_VOICE","QC_QA_TESTS"):
            require(os.environ.get(k)=="success",k+" not successful")
        qc.ci(ROOT,report)
        plan=qc.policy(ROOT/qc.PLAN,report)
        if plan:
            expected=set(plan["android"])|{"com.velaelina.cards."+x for x in EXTRA_ANDROID}
            require(len(expected)==57,"Mandatory QA Android plan mismatch")
            for profile in ("default","compact"):
                qc.junit(ROOT/"qa-reports"/profile/"xml",expected,report,profile+" Decision041")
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
        review_evidence=review(head)
    except (OSError,ValueError,TypeError,KeyError,AttributeError,subprocess.CalledProcessError) as e:
        report.add("QA041_EVIDENCE","Decision041/QAV06","candidate","complete QA-only evidence",str(e),"Resolve missing evidence; do not deliver.","BLOCKED")
    result={"schema":1,"mode":"QA_ONLY","status":report.status,"candidate_sha":head,"run_id":os.environ.get("GITHUB_RUN_ID"),"run_attempt":os.environ.get("GITHUB_RUN_ATTEMPT"),"review":review_evidence,"findings":report.findings,"release":"BLOCKED: temporary audio, physical listening, studio rights and final D1/D2/D3 not accepted","limitations":"B01: clean dedicated device/profile only; no in-place update or deletion"}
    out=ROOT/"qa-reports/qa-041-gate.json";out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(json.dumps(result,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps(result,ensure_ascii=False,indent=2))
    return {"PASS":0,"FAIL":1,"BLOCKED":2}[report.status]

if __name__=="__main__":sys.exit(main())
