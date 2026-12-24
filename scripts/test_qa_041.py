import json
import subprocess
import unittest
from qa_gate_041 import review_state, EXTRA_ANDROID
from qa_voice_041 import dictionary, spoken, verify, ROOT
from prepare_audio_assets import prepare, LIBRARY
import audio_inventory as ai

class QA041Test(unittest.TestCase):
    def test_exact_dictionary_and_nautical_bow(self):
        rows=dictionary(ROOT/"docs/localization/MASTER_DICTIONARY.csv")
        data,pb,_,_,_=ai.registered_inputs(ROOT)
        self.assertEqual(rows,ai.parse_dictionary(data,ai.strict_json(pb)["dictionary_sha256"])[1])
        # Historical pronunciation fixture is independent of future inventory size or wording.
        baseline=subprocess.check_output(["git","show","9ee08862360e2eb649983019a5499c1089139715:docs/localization/MASTER_DICTIONARY.csv"],cwd=ROOT)
        _,old=ai.parse_dictionary(baseline,"63c1e14fc3e4462693599da48b2da14d3bc53544285f4ed694d0a056fa7fe1f1")
        overrides={"voice.en.proa":{"text_sha256":ai.text_digest(old["proa"]["en"]),"spoken":"[[b'aU]]"}}
        self.assertEqual("[[b'aU]]",ai.spoken(old["proa"]["en"],"en","proa",overrides))
        current=ai.strict_json(pb)["pronunciation"]
        for cid,rule in current.items():
            _,lang,term=cid.split(".",2)
            self.assertEqual(rule["spoken"],spoken(rows[term][lang],lang,term))
        self.assertEqual(14,len(EXTRA_ANDROID))
        self.assertEqual(14,len(set(EXTRA_ANDROID)))
    def test_release_cannot_select_qa_overlay(self):
        with self.assertRaisesRegex(ValueError,"Release blocked"):
            prepare(library=LIBRARY,qa=True,require_licensed=True)
    def test_review_requires_trusted_bot_exact_sha_and_completed_clean(self):
        head="a"*40
        state={"commit_sha":head,"status":"completed","has_any_findings":False,"has_unresolved_findings":False}
        def comment(user=None, change=None):
            return {"id":1,"updated_at":"2026-12-12","user":user or {"id":199175422,"login":"chatgpt-codex-connector[bot]"},"body":"<!-- codex-review-state:v1 "+json.dumps({"code_review":{**state,**(change or {})}})+" -->"}
        self.assertEqual(1,review_state([comment()],head)["comment_id"])
        for c in [[],[comment({"id":1,"login":"other"})],[comment(change={"commit_sha":"b"*40})],[comment(change={"status":"running"})],[comment(change={"has_unresolved_findings":True})]]:
            with self.assertRaises(ValueError):review_state(c,head)
    def test_actual_qa_inventory_and_hash_negative(self):
        lib=ROOT/"qa-reports/voice-library"
        rows=dictionary(ROOT/"docs/localization/MASTER_DICTIONARY.csv")
        verify(LIBRARY,lib,rows)
        m=json.loads((lib/"audio_manifest.json").read_text())
        generated=ai.strict_json((lib/"qa_voice_provenance.json").read_bytes())["clips"]
        if generated:
            cid=generated[0]["id"]
        else:
            cid=next(cid for cid,c in m["clips"].items() if "file" in c["source"])
        p=lib/m["clips"][cid]["source"]["file"];data=p.read_bytes()
        try:
            p.write_bytes(data+b"x")
            with self.assertRaisesRegex(ValueError,"[Cc]hecksum|[Oo]gg|[Bb]ytes|[Hh]ash"):verify(LIBRARY,lib,rows)
        finally:p.write_bytes(data)
        verify(LIBRARY,lib,rows)
        mpath=lib/"audio_manifest.json";original=mpath.read_bytes()
        try:
            m=json.loads(original);lang=next(iter(m["voices"]));del m["voices"][lang][next(iter(m["voices"][lang]))]
            mpath.write_text(json.dumps(m),encoding="utf-8")
            with self.assertRaisesRegex(ValueError,"Incomplete voice IDs"):verify(LIBRARY,lib,rows)
        finally:mpath.write_bytes(original)
        verify(LIBRARY,lib,rows)

if __name__=="__main__":unittest.main()
