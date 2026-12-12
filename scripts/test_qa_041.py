import json
import unittest
from qa_gate_041 import review_state, EXTRA_ANDROID
from qa_voice_041 import dictionary, spoken, verify, ROOT
from prepare_audio_assets import prepare, LIBRARY

class QA041Test(unittest.TestCase):
    def test_exact_dictionary_and_nautical_bow(self):
        rows=dictionary(ROOT/"docs/localization/MASTER_DICTIONARY.csv")
        self.assertEqual(29,len(rows))
        self.assertEqual("[[b'aU]]",spoken(rows["proa"]["en"],"en","proa"))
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
        p=lib/"voice/en/proa.ogg";data=p.read_bytes()
        try:
            p.write_bytes(data+b"x")
            with self.assertRaisesRegex(ValueError,"Bad generated OGG/hash"):verify(LIBRARY,lib,rows)
        finally:p.write_bytes(data)
        verify(LIBRARY,lib,rows)
        mpath=lib/"audio_manifest.json";original=mpath.read_bytes()
        try:
            m=json.loads(original);del m["voices"]["ru"]["m06.question"]
            mpath.write_text(json.dumps(m),encoding="utf-8")
            with self.assertRaisesRegex(ValueError,"Incomplete voice IDs"):verify(LIBRARY,lib,rows)
        finally:mpath.write_bytes(original)
        verify(LIBRARY,lib,rows)

if __name__=="__main__":unittest.main()
