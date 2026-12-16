import json
from pathlib import Path
import tempfile
import unittest
import quality_gate as qc
from version_c_gate import BASE, C00_PATHS, check_paths, package_scope, outcomes, release_report
from qa_gate_041 import review_state

class VersionCChecks(unittest.TestCase):
    def test_foundation_diff_excludes_android(self):
        check_paths(["AGENTS.md",".github/workflows/version-c.yml"],C00_PATHS)
        for path in ["app/src/main/java/com/velaelina/cards/MainActivity.kt","app/build.gradle.kts",".github/workflows/android.yml","docs/localization/MASTER_DICTIONARY.csv"]:
            with self.assertRaises(ValueError):check_paths([path],C00_PATHS)
    def test_package_scope_requires_explicit_approval_and_exact_paths(self):
        good={"authorized":True,"decision":"DXXX","revision":1,"base_sha":BASE,"paths":["app/src/main/java/com/velaelina/cards/Example.kt"]}
        self.assertEqual((BASE,good["paths"]),package_scope(good))
        for bad in (None,{},dict(good,authorized=False),dict(good,base_sha="latest"),dict(good,paths=["app/**"]),dict(good,paths=[".github/workflows/version-c.yml"]),dict(good,paths=["app/build.gradle.kts"])):
            with self.assertRaises(ValueError):package_scope(bad)
        with self.assertRaises(ValueError):check_paths(["app/src/main/res/values/strings.xml"],good["paths"])
    def test_step_outcomes_never_treat_skips_as_success(self):
        outcomes({"A":"success"},("A",))
        for value in (None,"skipped","failure","cancelled","timeout"):
            with self.assertRaises(ValueError):outcomes({"A":value},("A",))
    def test_release_diagnostic_must_be_same_sha_and_blocked(self):
        data={"candidate_sha":BASE,"run_id":"8","run_attempt":"1","mode":"ci","status":"FAIL","sections":{"technical":"PASS","manual":"BLOCKED"}}
        release_report(data,BASE,"8","1")
        for changed in (dict(data,candidate_sha="a"*40),dict(data,run_attempt="2"),dict(data,status="PASS"),dict(data,sections={"technical":"FAIL","manual":"BLOCKED"}),dict(data,sections={"technical":"PASS","manual":"PASS"})):
            with self.assertRaises(ValueError):release_report(changed,BASE,"8","1")
    def test_review_requires_real_clean_exact_candidate(self):
        state={"commit_sha":BASE,"status":"completed","has_any_findings":False,"has_unresolved_findings":False}
        def c(**change):
            return {"id":1,"updated_at":"2026-12-12","user":{"id":199175422,"login":"chatgpt-codex-connector[bot]"},"body":"<!-- codex-review-state:v1 "+json.dumps({"code_review":dict(state,**change)})+" -->"}
        self.assertEqual(1,review_state([c()],BASE)["comment_id"])
        for comments in ([],[c(commit_sha="b"*40)],[c(status="running")],[c(has_unresolved_findings=True)]):
            with self.assertRaises(ValueError):review_state(comments,BASE)
    def test_actual_evidence_missing_or_tampered_fails(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            r=qc.Report();qc.junit(root,["example.C.test"],r,"fixture");self.assertNotEqual("PASS",r.status)
            (root/"TEST-x.xml").write_text('<testsuite tests="1" failures="0" errors="0" skipped="1"><testcase classname="example.C" name="test"><skipped/></testcase></testsuite>')
            r=qc.Report();qc.junit(root,["example.C.test"],r,"fixture");self.assertNotEqual("PASS",r.status)
            apk=root/"x.apk";apk.write_bytes(b"fixture"); checksum=root/"hash";checksum.write_text("0"*64+"  "+str(apk))
            r=qc.Report();qc.artifact(apk,checksum,r);self.assertNotEqual("PASS",r.status)
    def test_report_only_workflow_has_no_apk_upload(self):
        path=Path(__file__).resolve().parents[1]/".github/workflows/version-c.yml"
        workflow=path.read_text()
        # Check each upload step's actual path list, not the name of the artifact.
        import re
        uploads=re.findall(r"(?m)^\s+- name:[^\n]+\n(?:.*\n)*?\s+uses: actions/upload-artifact@v6\n(?:.*\n)*?(?=^\s+- name:|^  [a-z][a-z-]+:|\Z)",workflow)
        self.assertTrue(uploads,"No report upload step")
        for step in uploads:
            after=step.split("uses: actions/upload-artifact@v6",1)[1]
            self.assertNotIn(".apk",after)
            self.assertNotIn("qa-apk/",after)
            self.assertNotIn("app/build/outputs/",after)
        self.assertIn("control/c-scope-*",workflow)
        self.assertNotIn("Upload QA-only APK",workflow)
        self.assertNotIn("Prepare verified QA-only APK package",workflow)

    def control_trial(self, *, changed_paths=None, change=None, current_ancestor=True, branch="control/c-scope-c01-r1"):
        # Independent acceptance oracle: a registry-only PR from current C
        # can register a later explicit authorization; no product mutation.
        from unittest.mock import patch
        import copy
        import version_c_gate as vc
        current="a"*40
        candidate="b"*40
        previous={"schema":1,"baseline":BASE,"packages":{
            package:{"authorized":False,"revision":None,"decision":None,"base_sha":None,"paths":[]}
            for package in vc.PACKAGES.values()}}
        updated=copy.deepcopy(previous)
        updated["packages"]["C-01"]={"authorized":True,"revision":1,"decision":"DXXX",
            "base_sha":current,"paths":["app/src/main/java/com/velaelina/cards/Example.kt",vc.marker_path("C-01")],"unit_tests":["example.Unit.testOne"],"android_tests":["example.Android.testOne"]}
        if change is not None: change(updated)
        def fake_git(*args):
            if args==("rev-parse","HEAD"): return candidate
            if args==("diff","--name-only","--no-renames",current,candidate):
                return "\n".join(changed_paths if changed_paths is not None else [vc.SCOPES])
            if args==("show",current+":"+vc.SCOPES): return json.dumps(previous)
            if args==("show",candidate+":"+vc.SCOPES): return json.dumps(updated)
            raise AssertionError("Unexpected git call: "+repr(args))
        with patch.object(vc,"check_frozen"), patch.object(vc,"remote",return_value=current), \
             patch.object(vc,"ancestor",side_effect=lambda base,head: current_ancestor if base==current else True), \
             patch.object(vc,"git",side_effect=fake_git):
            return vc.scope(branch)

    def test_control_authorization_pr_route(self):
        scope=self.control_trial()
        self.assertEqual("a"*40,scope["target"])
        self.assertEqual(["docs/quality/version-c-scopes.json"],scope["paths"])

    def test_control_authorization_route_fails_closed(self):
        from version_c_gate import SCOPES
        for paths in ([SCOPES,"app/src/main/java/com/velaelina/cards/MainActivity.kt"],
                      [SCOPES,".github/workflows/version-c.yml"]):
            with self.assertRaises(ValueError): self.control_trial(changed_paths=paths)
        with self.assertRaises(ValueError): self.control_trial(current_ancestor=False)
        with self.assertRaises(ValueError):
            self.control_trial(change=lambda m:m["packages"]["C-01"].update(base_sha=BASE))
        with self.assertRaises(ValueError):
            self.control_trial(change=lambda m:m["packages"]["C-01"].update(paths=["app/**"]))
        with self.assertRaises(ValueError):
            self.control_trial(change=lambda m:m["packages"].update({"C-99":{}}))
        with self.assertRaises(ValueError):
            self.control_trial(changed_paths=["docs/STATUS.md"])
        with self.assertRaises(ValueError):
            self.control_trial(branch="feature/c01-ui")

    def test_functional_full_route(self):
        import version_c_gate as vc
        for branch in vc.PACKAGES:
            self.assertTrue(vc.full_route(branch,"push"))
        self.assertTrue(vc.full_route("control/c-scope-c01-r1","push"))
        self.assertFalse(vc.full_route("main","push"))
        self.assertFalse(vc.full_route("feature/c01-ui","pull_request"))

    def test_additional_test_registry_requires_exact_ids(self):
        import version_c_gate as vc
        record={"unit_tests":["example.Unit.testOne"],"android_tests":["example.Android.testOne"]}
        self.assertEqual(vc.test_ids(record), (set(record["unit_tests"]),set(record["android_tests"])))
        for bad in ({},dict(record,unit_tests=[]),dict(record,android_tests=["example.*"]),
                    dict(record,unit_tests=["example.Unit.testOne"]*2)):
            with self.assertRaises(ValueError):vc.test_ids(bad)

    def test_admission_rejects_nonpass_or_stale_evidence(self):
        import version_c_gate as vc
        head="b"*40;target="a"*40
        result={"candidate_sha":head,"target_sha":target,"run_id":"8","run_attempt":"2",
                "branch":"feature/c01-ui","status":"PASS","technical":"PASS","review":{"comment_id":1}}
        vc.admission_evidence(result,head,target,"8","2","feature/c01-ui")
        for bad in (dict(result,status="BLOCKED"),dict(result,technical="FAIL"),
                    dict(result,target_sha=BASE),dict(result,run_attempt="1"),
                    dict(result,review=None),dict(result,candidate_sha=BASE)):
            with self.assertRaises(ValueError):vc.admission_evidence(bad,head,target,"8","2","feature/c01-ui")

    def test_isolated_revert_preserves_other_package(self):
        from version_c_recovery import rehearse,run
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            def g(*args):return run(*args,cwd=root)
            g("init","-b","main")
            g("config","user.name","fixture")
            g("config","user.email","fixture@example.invalid")
            (root/"a").write_text("baseline")
            g("add","a");g("commit","-m","base")
            g("checkout","-b","package")
            (root/"a").write_text("package")
            g("add","a");g("commit","-m","package")
            g("checkout","main");g("merge","--no-ff","package","-m","integrate")
            merge=g("rev-parse","HEAD")
            (root/"b").write_text("other package")
            g("add","b");g("commit","-m","other package")
            final=g("rev-parse","HEAD")
            evidence=rehearse(final,merge,root)
            self.assertEqual(["a"],evidence["paths"])
            self.assertEqual(final,g("rev-parse","HEAD"))
            self.assertEqual("package",(root/"a").read_text())
            self.assertEqual("other package",(root/"b").read_text())
            (root/"a").write_text("baseline")
            g("add","a")
            self.assertEqual(g("write-tree"),evidence["tree"])
            self.assertEqual("SOURCE_REVERT_ONLY",evidence["status"])

    def test_control_cannot_unregister_landed_test(self):
        from unittest.mock import patch
        import version_c_gate as vc
        base="a"*40; head="b"*40
        marker=vc.marker_path("C-01")
        plan={"unit_tests":["x.U.testOne"],"android_tests":["x.A.testOne"]}
        previous={"packages":{"C-01":plan}}
        def check(new, expect_pass):
            updated={"packages":{"C-01":new}}
            def g(*args):
                if args[:3]==("ls-tree","-r","--name-only"):return marker
                if args==("show",base+":"+vc.SCOPES):return json.dumps(previous)
                if args==("show",head+":"+vc.SCOPES):return json.dumps(updated)
                if args in [("show",base+":"+marker),("show",head+":"+marker)]:return json.dumps(plan)
                raise AssertionError(args)
            with patch.object(vc,"git",side_effect=g):
                if expect_pass:self.assertEqual((set(plan["unit_tests"]),set(plan["android_tests"])),vc.extra_tests("control/c-scope-c01-r2",base,head))
                else:
                    with self.assertRaises(ValueError):vc.extra_tests("control/c-scope-c01-r2",base,head)
        check(dict(plan,unit_tests=["x.U.other"]),False)
        check(dict(plan,unit_tests=["x.U.testOne","x.U.other"]),True)

    def test_revocation_and_reauthorization_revision(self):
        import copy
        import version_c_gate as vc
        base="a"*40
        prior={"schema":1,"baseline":BASE,"packages":{
            p:{"authorized":False,"revision":None,"decision":None,"base_sha":None,"paths":[]}
            for p in vc.PACKAGES.values()}}
        record={"authorized":True,"revision":1,"decision":"DXXX","base_sha":base,
                "paths":[vc.marker_path("C-01")],"unit_tests":["x.U.testOne"],"android_tests":["x.A.testOne"]}
        prior["packages"]["C-01"]=record
        revoked=copy.deepcopy(prior);revoked["packages"]["C-01"].update(authorized=False,revision=2)
        vc.check_control_manifest(prior,revoked,base,[vc.SCOPES])
        changed=copy.deepcopy(revoked);changed["packages"]["C-01"].update(authorized=True,revision=2)
        with self.assertRaises(ValueError):vc.check_control_manifest(revoked,changed,base,[vc.SCOPES])
        changed["packages"]["C-01"]["revision"]=3
        vc.check_control_manifest(revoked,changed,base,[vc.SCOPES])

    def test_full_report_producer_is_consumable_by_admission(self):
        import version_c_gate as vc
        head="b"*40;target="a"*40
        report=qc.Report()
        # This is the actual full() serializer, not a separately invented JSON.
        result=vc.full_result(head,target,"8","2",vc.FOUNDATION,"PASS",report,{"comment_id":1})
        actual=json.loads(json.dumps(result))
        vc.admission_evidence(actual,head,target,"8","2",vc.FOUNDATION)
        with self.assertRaises(ValueError):
            vc.admission_evidence(actual,head,BASE,"8","2",vc.FOUNDATION)
        report.add("fixture","D042","test","PASS","missing","Run required tests","BLOCKED")
        blocked=vc.full_result(head,target,"8","2",vc.FOUNDATION,"PASS",report,{"comment_id":1})
        with self.assertRaises(ValueError):
            vc.admission_evidence(blocked,head,target,"8","2",vc.FOUNDATION)

    def test_frame_rev5_route_is_exact_and_one_time(self):
        from unittest.mock import patch
        import version_c_gate as vc
        branch="fix/c00-frame-sync-r5"
        current="9d4909a821a674d0a8bc923214df11ec8c2c61a1"
        candidate="b"*40
        folder="app/src/androidTest/java/com/velaelina/cards/"
        blobs={
            folder+"C00FrameCapture.kt":"d08cbadf85477557e85d411a82e5e1407667bd1a",
            folder+"C00FrameCaptureTest.kt":"028df7e0eaef29fd06abc7c1c5036b5c4711b484",
            folder+"IntegrationMissionScreenTest.kt":"7626150bf62bcf9184802bac3c61be814b013a0e",
            folder+"SharedHeaderTest.kt":"37e465304aa9507326a2f7310a1cf860f1b86c6c"}
        paths=set(blobs)|{".github/workflows/version-c.yml","scripts/version_c_gate.py",
            "scripts/test_version_c_gate.py","scripts/run_c00_frame_profile.sh",
            "docs/DECISIONS.md","docs/STATUS.md","docs/VERSION_C_CONTROL.md"}
        def trial(*,remote=current,head=candidate,actual=paths,pins=blobs,ancestry=True,route=branch):
            def fake_git(*args):
                if args==("rev-parse","HEAD"):return head
                if args==("diff","--name-only","--no-renames",remote,head):
                    return "\n".join(sorted(actual))
                if args[:2]==("ls-tree",head):
                    p=args[2]
                    return "100644 blob "+pins[p]+"\t"+p
                raise AssertionError(args)
            with patch.object(vc,"check_frozen"),patch.object(vc,"remote",return_value=remote), \
                 patch.object(vc,"ancestor",return_value=ancestry),patch.object(vc,"git",side_effect=fake_git):
                return vc.scope(route)
        self.assertEqual(paths,set(trial()["paths"]))
        self.assertTrue(vc.full_route(branch,"push"))
        for bad in ("diagnostic/c00-r3-pixels","fix/c00-frame-sync-r5-extra","main"):
            self.assertFalse(vc.full_route(bad,"push"))
            with self.assertRaises(ValueError):trial(route=bad)
        for kwargs in ({"remote":"a"*40},{"head":current},{"ancestry":False},
                       {"actual":paths-{"docs/STATUS.md"}},
                       {"actual":paths|{"app/src/main/AndroidManifest.xml"}},
                       {"pins":dict(blobs,**{folder+"C00FrameCapture.kt":"0"*40})}):
            with self.assertRaises(ValueError):trial(**kwargs)

    def test_frame_ids_are_permanent_and_missing_one_fails(self):
        import version_c_gate as vc
        base={"fixture.Baseline.t"+str(i) for i in range(57)}
        names=("FRAME01_rejectHomeEvenIfOraclePixelLooksCorrect",
               "FRAME02_rejectPreviousHeaderGeneration",
               "FRAME03_badPixelOnMatchingFrameMustFailWithoutRetry",
               "FRAME04_deadlineAndLateFrameFailClosed",
               "FRAME05_correctFrameAcceptedWithoutRetry",
               "FRAME06_markerDoesNotMoveMeasuredNodeAndChangesWithGeneration")
        mandatory={"com.velaelina.cards.C00FrameCaptureTest."+n for n in names}
        expected=base|mandatory|{"fixture.Package.newTest"}
        self.assertEqual(expected,vc.required_android(base,{"fixture.Package.newTest"}))
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            def xml(ids):
                cases="".join('<testcase classname="'+n.rsplit(".",1)[0]+'" name="'+n.rsplit(".",1)[1]+'"/>' for n in sorted(ids))
                (root/"TEST-frames.xml").write_text('<testsuite tests="'+str(len(ids))+'" failures="0" errors="0" skipped="0">'+cases+'</testsuite>')
            xml(expected-mandatory)
            report=qc.Report();qc.junit(root,expected,report,"missing FRAME")
            self.assertNotEqual("PASS",report.status)
            xml(expected);report=qc.Report();qc.junit(root,expected,report,"all FRAME")
            self.assertEqual("PASS",report.status)
        for reserved in ("app/src/androidTest/java/com/velaelina/cards/C00FrameCapture.kt",
                         "app/src/androidTest/java/com/velaelina/cards/C00FrameCaptureTest.kt",
                         "scripts/run_c00_frame_profile.sh"):
            record={"authorized":True,"decision":"DXXX","revision":1,"base_sha":BASE,"paths":[reserved]}
            with self.assertRaises(ValueError):vc.package_scope(record)

    def test_frame_export_fails_closed(self):
        import hashlib,struct,zlib
        import version_c_gate as vc
        def chunk(name,data):
            return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data)&0xffffffff)
        png=b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",1,1,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(b"\x00\x01\x02\x03"))+chunk(b"IEND",b"")
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            with self.assertRaises(ValueError):vc.verify_frame_evidence(root)
            names=("m04-steering","hdr01-4","hdr01-6","hdr01-7","hdr01-8")
            def write(name):
                (root/(name+".png")).write_bytes(png)
                meta={"name":name,"bitmapWidth":1,"bitmapHeight":1,"sha256":hashlib.sha256(png).hexdigest()}
                if name.endswith("-frame"):
                    meta["frame"]={"generation":1,"matched":True,"elapsedMs":500}
                (root/(name+".json")).write_text(json.dumps(meta))
            for n in names:write(n);write(n+"-frame")
            write("frame-fixture-1-frame");write("frame-fixture-2-frame")
            self.assertEqual(12,len(vc.verify_frame_evidence(root)))
            (root/"hdr01-4-frame.png").write_bytes(png+b"x")
            with self.assertRaises(ValueError):vc.verify_frame_evidence(root)
            write("hdr01-4-frame")
            meta=json.loads((root/"hdr01-4-frame.json").read_text())
            meta["frame"]["elapsedMs"]=5000
            (root/"hdr01-4-frame.json").write_text(json.dumps(meta))
            with self.assertRaises(ValueError):vc.verify_frame_evidence(root)


    def test_audio_route_bound_to_reviewed_registration(self):
        import version_c_gate as vc
        from unittest.mock import patch
        current='a'*40;head='b'*40
        paths=['scripts/audio_inventory.py',vc.ai.POLICY_FILE]
        rec={'branch':vc.AUDIO_BRANCH,'pre_registration_base':vc.AUDIO_PRE_REGISTRATION_BASE,'owner_acceptance_comment':7754472795,'authorization_issue':22,'paths':paths}
        def trial(*,actual=paths,parents=None,tree='c'*40,ancestry=True,record=rec):
            def fake_git(*args):
                if args==('rev-list','--parents','-n','1',current):return ' '.join(parents or [current,vc.AUDIO_PRE_REGISTRATION_BASE,vc.AUDIO_REGISTRATION_HEAD])
                if args==('rev-parse',current+'^{tree}'):return tree
                if args==('rev-parse',vc.AUDIO_REGISTRATION_HEAD+'^{tree}'):return 'c'*40
                raise AssertionError(args)
            with patch.object(vc,'git',side_effect=fake_git),patch.object(vc,'ancestor',return_value=ancestry),patch.object(vc,'audio_registration_at',return_value=rec),patch.object(vc.ai,'registration',return_value=record),patch.object(vc.ai,'load_registry'):
                return vc.check_audio_route(current,head,actual)
        self.assertEqual(trial(),rec);self.assertTrue(vc.full_route(vc.AUDIO_BRANCH,'push'))
        for kw in ({'actual':paths+['app/src/main/AndroidManifest.xml']},{'actual':paths[:-1]},{'parents':[current,vc.AUDIO_PRE_REGISTRATION_BASE]},{'tree':'d'*40},{'ancestry':False},{'record':dict(rec,authorization_issue=99)}):
            with self.assertRaises(ValueError):trial(**kw)
        for path in vc.AUDIO_RESERVED:
            with self.assertRaises(ValueError):vc.package_scope({'authorized':True,'revision':1,'decision':'TEST','base_sha':BASE,'paths':[path]})

    def test_audio_evidence_requires_exact_ids_and_identity(self):
        import version_c_gate as vc
        expected=['test_audio_inventory.Test.test_one','test_audio_inventory.Test.test_two']
        registration={'python_tests':expected};head='a'*40
        report=dict(schema=1,candidate_sha=head,run_id='1',run_attempt='1',passed=expected,tests=2,failures=0,errors=0,skips=0,unexpected_successes=0,expected_failures=0)
        vc.audio_test_evidence(report,head,'1','1',registration)
        for change in ({'passed':expected[:-1]},{'passed':[expected[0]]*2},{'tests':3},{'skips':1},{'failures':1},{'candidate_sha':'b'*40},{'run_attempt':'2'}):
            with self.assertRaises(ValueError):vc.audio_test_evidence(dict(report,**change),head,'1','1',registration)

    def test_audio_control_is_append_only(self):
        import version_c_gate as vc
        a=vc.ai;rec={'schema':1,'task':'VE-C-AUDIO-01','revision':2,'policy_files':{a.POLICY_FILE:'a'*64,a.REFERENCE_FILE:'b'*64}}
        old=a.MARKER_BEGIN+'\n```json\n'+json.dumps(rec)+'\n```\n'+a.MARKER_END
        def entry(n):
            r={'schema':1,'resources':[str(n)]};p={'schema':1,'references_sha256':a.digest(a.canonical(r))}
            return dict(decision='TEST '+str(n),policy=p,references=r,policy_sha256=a.digest(a.canonical(p)),references_sha256=a.digest(a.canonical(r)))
        def append(items):return old+'\n'+a.DATA_BEGIN+'\n```json\n'+json.dumps({'schema':1,'entries':items})+'\n```\n'+a.DATA_END
        one=entry(1);two=entry(2)
        vc.check_audio_control(old,append([one]));vc.check_audio_control(append([one]),append([one,two]))
        for changed in (old,append([two]),append([two,one]),append([dict(one,policy_sha256='0'*64)])):
            with self.assertRaises(ValueError):vc.check_audio_control(append([one]),changed)

if __name__=="__main__":unittest.main()
