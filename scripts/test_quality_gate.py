"""Independent negative fixtures; no production files modified."""
import csv, json, tempfile, unittest
from pathlib import Path
from quality_gate import (Report, audit, dictionary, resources, audio, junit, steps, artifact, scope, sha, LANGS, RES, AUDIO, PACKAGE, DICTIONARY, REQUIRED_STEPS, context_check, policy, human_gate)

# Independently specified minimal legacy fixture, not a production registry.
FIXTURE_LOCALIZATION={"reference_only":["label_current_stars"],"aliases":{"finish":["mission_view_result"]},"layouts":{"layout_m06_question":"m06_question"}}
def fixture_resources(root,rows,r):
    return resources(root,rows,r,localization=FIXTURE_LOCALIZATION)

class GateTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name);self.r=Report()
    def write(self,path,content):
        p=self.root/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(content,encoding="utf-8");return p
    def codes(self):return {f["check"] for f in self.r.findings}
    def source(self,name="Elina Sailing Coach",locale="attempt.locale",desc="stringResource(R.string.boat)",draft=""):
        self.write(RES+"/values/strings.xml",f'<resources><string name="app_name">{name}</string><string name="title">{name}</string><string name="regata_locked">Regata</string></resources>')
        self.write(PACKAGE+"/TrainingLesson.kt",f"audio.playVoice(term,{locale})")
        self.write(PACKAGE+"/M03Field.kt","contentDescription = "+desc)
        self.write(PACKAGE+"/MainActivity.kt",draft)
    def rows(self):
        return {"home_play":{"kind":"text","es":"Jugar","en":"Play","fr":"Jouer","ru":"Играть","voice_id":""},"proa":{"kind":"voice","es":"Proa","en":"Bow","fr":"Proue","ru":"Нос","voice_id":"proa"}}
    def translations(self):
        for lang in LANGS:
            d="values" if lang=="es" else "values-"+lang
            self.write(RES+"/"+d+"/strings.xml",f'<resources><string name="home_play">{self.rows()["home_play"][lang]}</string></resources>')
    def manifest(self,wrong=False,rights="verified",changed=False):
        clips={};voices={}
        for lang in LANGS:
            p=self.write(AUDIO+"/"+lang+".ogg","fixture-"+lang)
            k="voice."+lang+".proa"
            clips[k]={"category":"voice","source":{"file":lang+".ogg","sha256":sha(p)},"license":{"status":rights}}
            voices[lang]={"proa":k}
        if wrong: voices["en"]["proa"]="voice.es.proa"
        if changed:self.write(AUDIO+"/en.ogg","changed")
        self.write(AUDIO+"/audio_manifest.json",json.dumps(dict(active_languages=list(LANGS),voices=voices,clips=clips,events={})))
    def xml(self,case='<testcase classname="T" name="test"/>',extra="",count=1):
        return self.write("reports/TEST-a.xml",f'<testsuite tests="{count}" {extra}>{case}</testsuite>')
    def test_old_name(self):
        self.source(name="Vela Elina Cards");audit(self.root,self.r);self.assertIn("SOURCE_NAME",self.codes())
    def test_fixed_locale(self):
        self.source(locale='"es"');audit(self.root,self.r);self.assertIn("SOURCE_FIXED_LOCALE",self.codes())
    def test_talkback(self):
        self.source(desc='"Barco 1"');audit(self.root,self.r);self.assertIn("SOURCE_TALKBACK",self.codes())
    def test_draft(self):
        self.source(draft="Text(stringResource(R.string.draft))");audit(self.root,self.r);self.assertIn("SOURCE_DRAFT_LABEL",self.codes())
    def test_correct_source(self):
        self.source();audit(self.root,self.r);self.assertEqual(self.r.status,"PASS")
    def test_missing_dictionary(self):
        self.assertIsNone(dictionary(self.root,self.r));self.assertEqual(self.r.status,"BLOCKED")
    def test_empty_dictionary(self):
        self.write(DICTIONARY,"resource_id,kind,es,en,fr,ru,status,source,voice_id\n");self.assertIsNone(dictionary(self.root,self.r))
    def test_missing_translation(self):
        self.translations();(self.root/RES/"values-fr/strings.xml").unlink();fixture_resources(self.root,self.rows(),self.r);self.assertIn("RESOURCE_MISSING",self.codes())
    def test_wrong_translation(self):
        self.translations();self.write(RES+"/values-en/strings.xml",'<resources><string name="home_play">Jugar</string></resources>');fixture_resources(self.root,self.rows(),self.r);self.assertIn("RESOURCE_MISMATCH",self.codes())
    def test_qualifier(self):
        self.translations();self.write(RES+"/values-fr-rFR/strings.xml",'<resources><string name="home_play">Jugar</string></resources>');fixture_resources(self.root,self.rows(),self.r);self.assertIn("RESOURCE_OVERRIDE",self.codes())
    def test_correct_resources(self):
        self.translations();fixture_resources(self.root,self.rows(),self.r);self.assertEqual(self.r.status,"PASS")
    def test_decision040_reference_alias_and_layout_exact(self):
        rows=self.rows()
        rows["label_current_stars"]={"kind":"text","runtime_use":"reference_only_no_extra_label","visibility":"reference",**{l:"Reference" for l in LANGS}}
        rows["m06_question"]={"kind":"text",**{l:"Approved question" for l in LANGS}}
        rows["mission_view_result"]={"kind":"text",**{l:"Result" for l in LANGS}}
        for lang in LANGS:
            d="values" if lang=="es" else "values-"+lang
            self.write(RES+"/"+d+"/strings.xml",'<resources><string name="home_play">'+rows["home_play"][lang]+'</string><string name="m06_question">Approved question</string><string name="layout_m06_question">Approved\\nquestion</string><string name="mission_view_result">Result</string><string name="finish">Result</string></resources>')
        fixture_resources(self.root,rows,self.r);self.assertEqual(self.r.status,"PASS")
        p=self.root/RES/"values-fr/strings.xml"
        p.write_text(p.read_text().replace("Approved\\nquestion","Changed\\nquestion").replace('name="finish">Result','name="finish">Wrong'),encoding="utf-8")
        fixture_resources(self.root,rows,self.r);self.assertEqual(2,sum(f["check"]=="RESOURCE_MISMATCH" for f in self.r.findings))
    def test_unapproved_reference_and_layout_still_fail(self):
        rows=self.rows()
        rows["home_play"].update(runtime_use="reference_only_no_extra_label",visibility="reference")
        self.translations()
        p=self.root/RES/"values-en/strings.xml"
        p.write_text(p.read_text().replace("</resources>",'<string name="layout_home_play">Play</string></resources>'),encoding="utf-8")
        fixture_resources(self.root,rows,self.r)
        self.assertIn("RESOURCE_REFERENCE",self.codes());self.assertIn("RESOURCE_UNREGISTERED",self.codes())
    def test_wrong_audio(self):
        self.manifest(wrong=True);audio(self.root,self.rows(),self.r);self.assertIn("AUDIO_ROUTE",self.codes())
    def test_rights(self):
        self.manifest(rights="unverified");audio(self.root,self.rows(),self.r);self.assertIn("AUDIO_RIGHTS",self.codes())
    def test_audio_hash(self):
        self.manifest(changed=True);audio(self.root,self.rows(),self.r);self.assertIn("AUDIO_HASH",self.codes())
    def test_audio_restore(self):
        self.manifest();audio(self.root,self.rows(),self.r);self.assertEqual(self.r.status,"PASS")
    def test_missing_report(self):
        junit(self.root/"reports",["T.test"],self.r,"default");self.assertIn("JUNIT_MISSING",self.codes())
    def test_empty_report(self):
        self.xml("",count=0);junit(self.root/"reports",["T.test"],self.r,"default");self.assertIn("JUNIT_INVALID",self.codes())
    def test_missing_test(self):
        self.xml();junit(self.root/"reports",["T.migration"],self.r,"default");self.assertIn("JUNIT_MISSING_TEST",self.codes())
    def test_skipped(self):
        self.xml('<testcase classname="T" name="test"><skipped/></testcase>',extra='skipped="1"');junit(self.root/"reports",["T.test"],self.r,"compact");self.assertIn("JUNIT_NONPASS",self.codes())
    def test_logic_failure(self):
        self.xml('<testcase classname="T" name="test"><failure message="score 3 != 4"/></testcase>',extra='failures="1"');junit(self.root/"reports",["T.test"],self.r,"unit");self.assertIn("JUNIT_NONPASS",self.codes())
    def test_migration_error(self):
        self.xml('<testcase classname="T" name="test"><error message="missing data"/></testcase>',extra='errors="1"');junit(self.root/"reports",["T.test"],self.r,"unit");self.assertIn("JUNIT_NONPASS",self.codes())
    def test_count(self):
        self.xml(count=2);junit(self.root/"reports",["T.test"],self.r,"default");self.assertIn("JUNIT_SUMMARY",self.codes())
    def test_valid_junit(self):
        self.xml();junit(self.root/"reports",["T.test"],self.r,"default");self.assertEqual(self.r.status,"PASS")
    def test_disabled_step(self):
        s={k:"success" for k in REQUIRED_STEPS};s.pop("compact");steps(s,self.r);self.assertIn("STEP_NONPASS",self.codes())
    def test_timeout(self):
        s={k:"success" for k in REQUIRED_STEPS};s["default"]="cancelled";steps(s,self.r);self.assertEqual(self.r.status,"BLOCKED")
    def test_valid_steps(self):
        steps({k:"success" for k in REQUIRED_STEPS},self.r);self.assertEqual(self.r.status,"PASS")
    def test_changed_apk(self):
        p=self.write("app.apk","old");c=self.write("sha.txt",sha(p)+"  "+str(p));p.write_text("changed");artifact(p,c,self.r);self.assertIn("ARTIFACT_CHANGED",self.codes())
    def test_valid_apk(self):
        p=self.write("app.apk","good");c=self.write("sha.txt",sha(p)+"  "+str(p));artifact(p,c,self.r);self.assertEqual(self.r.status,"PASS")
    def test_scope(self):
        scope(["app/src/main/res/values/strings.xml"],self.r);self.assertIn("SCOPE_CHANGE",self.codes())
    def test_scope_ok(self):
        scope(["scripts/quality_gate.py","docs/QA_GATE.md"],self.r);self.assertEqual(self.r.status,"PASS")

    def test_wrong_sha(self):
        context_check("a"*40,{"GITHUB_SHA":"b"*40,"GITHUB_ACTIONS":"true","GITHUB_RUN_ID":"1","GITHUB_RUN_ATTEMPT":"1"},self.r);self.assertIn("CI_ID",self.codes())
    def test_bad_attempt(self):
        context_check("a"*40,{"GITHUB_SHA":"a"*40,"GITHUB_ACTIONS":"true","GITHUB_RUN_ID":"1","GITHUB_RUN_ATTEMPT":"0"},self.r);self.assertIn("CI_ID",self.codes())
    def test_valid_context(self):
        context_check("a"*40,{"GITHUB_SHA":"a"*40,"GITHUB_ACTIONS":"true","GITHUB_RUN_ID":"1","GITHUB_RUN_ATTEMPT":"1"},self.r);self.assertEqual(self.r.status,"PASS")
    def test_changed_policy(self):
        p=self.write("plan.json",'{"source_sha":"bc614b965b3c6dcf4d5ade0e2a2001fad7b44ccf","unit":["fake"],"android":["fake"]}')
        self.assertIsNone(policy(p,self.r));self.assertIn("POLICY_CHANGED",self.codes())
    def test_human_gate_blocks(self):
        human_gate(self.r);self.assertEqual(self.r.status,"BLOCKED");self.assertIn("REVIEW_EVIDENCE",self.codes())
    def test_relative_artifact_path(self):
        p=self.write("app.apk","old");c=self.write("sha.txt",sha(p)+"  app.apk")
        artifact(p,c,self.r,"app.apk");self.assertEqual(self.r.status,"PASS")
        p.write_text("changed");artifact(p,c,self.r,"app.apk");self.assertIn("ARTIFACT_CHANGED",self.codes())
    def test_retired_keys_may_be_removed(self):
        self.source()
        self.write(RES+"/values/strings.xml",'<resources><string name="app_name">Elina Sailing Coach</string></resources>')
        audit(self.root,self.r);self.assertEqual(self.r.status,"PASS")
    def test_duplicate_source_key(self):
        self.source()
        self.write(RES+"/values/strings.xml",'<resources><string name="app_name">Elina Sailing Coach</string><string name="app_name">Elina Sailing Coach</string></resources>')
        audit(self.root,self.r);self.assertIn("SOURCE_DUPLICATE",self.codes())

    def test_quality_diagnostic_runs_on_every_b_pull_request(self):
        # QC-P1-01: no candidate head may bypass the executed fast check.
        workflow = (Path(__file__).resolve().parents[1] / ".github/workflows/android.yml").read_text(encoding="utf-8")
        job = workflow.split("\n  quality-control:\n", 1)[1]
        condition = next(line.strip() for line in job.splitlines() if line.strip().startswith("if:"))
        expected = "if: ${{ (github.event_name == 'push' && github.ref == 'refs/heads/development/version-b') || (github.event_name == 'pull_request' && github.base_ref == 'development/version-b') }}"
        self.assertEqual(expected, condition)

if __name__=="__main__": unittest.main()
