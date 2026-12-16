import hashlib
import json
import shutil
import tempfile
import unittest
import zipfile
import subprocess
import tarfile
import io
from unittest.mock import patch
import prepare_audio_assets as packer
from pathlib import Path
from prepare_audio_assets import ASSETS, LIBRARY, ART_PACKS, M03_HANDOVER, prepare, mission_art, stage_assets
import audio_inventory as ai

ROOT = Path(__file__).resolve().parents[1]
BASE_SHA = "9ee08862360e2eb649983019a5499c1089139715"
BASE_DICT = "63c1e14fc3e4462693599da48b2da14d3bc53544285f4ed694d0a056fa7fe1f1"

class AudioAssetsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        # Freeze historical assertions to the exact C00 source, not a future
        # production manifest. All original voice, art and rights assertions stay.
        fixture = tempfile.TemporaryDirectory(prefix="vela-original-audio-")
        cls.addClassCleanup(fixture.cleanup)
        cls.frozen = Path(fixture.name)
        paths = ("app/src/main", "docs/localization/MASTER_DICTIONARY.csv",
                 "design/VELA_M03_HANDOVER_v1.0.0.zip")
        archive = subprocess.check_output(["git", "archive", BASE_SHA, *paths], cwd=ROOT)
        with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
            tar.extractall(cls.frozen, filter="data")
        assert ai.digest((cls.frozen / ai.DICTIONARY_FILE).read_bytes()) == BASE_DICT
        # Only the independently reviewed immutable initial policy files are
        # copied. Later append-only data registrations cannot change the fixture.
        text = (ROOT / ai.CONTROL_FILE).read_text(encoding="utf-8")
        rec = ai.registration(text)
        block = text.split(ai.MARKER_BEGIN, 1)[1].split(ai.MARKER_END, 1)[0]
        (cls.frozen / ai.CONTROL_FILE).write_text(ai.MARKER_BEGIN + block + ai.MARKER_END + "\n", encoding="utf-8")
        for path, digest in rec["policy_files"].items():
            data = (ROOT / path).read_bytes()
            assert ai.digest(data) == digest
            (cls.frozen / path).write_bytes(data)

    def assert_current_sources(self, root, runtime, packed, manifest):
        # Expected current selections and byte/record identities come from the
        # reviewed registration, not from historical rights or the packed APK.
        data, pb, ph, rb, rh = ai.registered_inputs(root)
        policy = ai.checked_record(pb, ph)
        self.assertEqual(set(runtime["clips"]), set(policy["source_bindings"]))
        for cid, binding in policy["source_bindings"].items():
            actual = runtime["clips"][cid]
            source = manifest["clips"][cid]
            self.assertEqual(ai.record_hash(source), binding["record_sha256"])
            self.assertEqual(ai.digest(packed[actual["path"]]), binding["bytes_sha256"])
            self.assertEqual(actual["license"], source["license"])
        self.assertEqual(runtime["voices"], manifest["voices"])
        self.assertEqual(runtime["events"], manifest["events"])

    def manifest(self, library=LIBRARY):
        return json.loads((library / "audio_manifest.json").read_text())

    def stage(self, tmp, m, source=LIBRARY):
        library = Path(tmp) / "library"
        shutil.copytree(source, library)
        (library / "audio_manifest.json").write_text(json.dumps(m))
        return library

    def test_selected_original_bytes_and_images(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "generated"
            runtime, packed, pending = prepare(output=out)
            m = self.manifest()
            self.assert_current_sources(ROOT, runtime, packed, m)
            for clip_id, clip in runtime["clips"].items():
                record = m["clips"][clip_id]
                src = record["source"]
                if "archive" in src:
                    with zipfile.ZipFile(ASSETS / src["archive"]) as z:
                        expected = z.read(src["entry"])
                else:
                    expected = (LIBRARY / src["file"]).read_bytes()
                self.assertEqual(expected, packed[clip["path"]])
                self.assertEqual(hashlib.sha256(expected).hexdigest(), clip["sha256"])
            for archive, names in ART_PACKS.items():
                with zipfile.ZipFile(ASSETS / archive) as src, zipfile.ZipFile(out / archive) as dst:
                    self.assertEqual(set(dst.namelist()), names)
                    for n in names:
                        self.assertEqual(src.read(n),dst.read(n))
            self.assertEqual(len(packed),len({x["sha256"] for x in runtime["clips"].values()}))
            self.assertEqual(set(x.name for x in (out/"audio/clips").iterdir()),{Path(x).name for x in packed})
            self.assertFalse((out/"vela_parts_assets.zip").exists())

    def test_replace_one_event_without_changing_other_event_or_code(self):
        # The specific legacy replacement is a fixed regression fixture.
        library = self.frozen / "app/src/main/audio_library"
        assets = self.frozen / "app/src/main/assets"
        with patch.object(packer, "ROOT", self.frozen), patch.object(packer, "M03_HANDOVER", self.frozen / "design/VELA_M03_HANDOVER_v1.0.0.zip"):
            original, _, _ = prepare(library=library, assets=assets)
            m = self.manifest(library)
            with tempfile.TemporaryDirectory() as tmp:
                lib=self.stage(tmp,m,library)
                out=Path(tmp)/"generated"
                # Synthetic fixture reuses a known existing OGG; never publish it as a new approved sound.
                with zipfile.ZipFile(assets/"vela_parts_assets_v2.zip") as z:
                    new=z.read("finish.ogg")
                (lib/"test.ogg").write_bytes(new)
                m["clips"]["fixture.replacement"]={"source":{"file":"test.ogg","sha256":hashlib.sha256(new).hexdigest()},
                    "category":"characters","volume":0.8,"license":{"status":"unverified","identifier":"UNKNOWN","source":"test fixture","notes":"not published"}}
                m["events"]["seagull.ups"]="fixture.replacement"
                (lib/"audio_manifest.json").write_text(json.dumps(m))
                (lib/"unselected.ogg").write_bytes(b"not audio; must not be packed")
                # A candidate manifest cannot approve itself. The production path must reject it.
                with self.assertRaisesRegex(ValueError,"Event map differs from policy|Source manifest differs"):
                    prepare(library=lib,assets=assets,output=out)
                # Independently simulated approved data revision, for this test only.
                data,pb,_,rb,rh=ai.registered_inputs(self.frozen)
                policy=ai.strict_json(pb);policy["events"]=m["events"]
                c=m["clips"]["fixture.replacement"]
                policy["source_bindings"]["fixture.replacement"]={"record_sha256":ai.record_hash(c),"bytes_sha256":c["source"]["sha256"]}
                new_policy=ai.canonical(policy)
                planned=ai.plan(data,new_policy,ai.digest(new_policy),rb,rh,m,"preview")
                updated,packed,_=ai.build(planned,m,lib,assets)
                stage_assets(assets,out,updated,packed)
                self.assertEqual(original["voices"],updated["voices"])
                for key, value in original["events"].items():
                    if key!="seagull.ups": self.assertEqual(value,updated["events"][key])
                self.assertEqual(updated["events"]["seagull.ups"],"fixture.replacement")
                self.assertEqual(updated["clips"]["fixture.replacement"]["sha256"],hashlib.sha256(new).hexdigest())
                self.assertFalse((out/"unselected.ogg").exists())
                self.assertEqual({x.name for x in (out/"audio/clips").iterdir()},{Path(x).name for x in packed})


    def assert_m03_history(self):
        frozen = self.frozen
        library = frozen / "app/src/main/audio_library"
        assets = frozen / "app/src/main/assets"
        historical = frozen / "design/VELA_M03_HANDOVER_v1.0.0.zip"
        with patch.object(packer, "ROOT", frozen), patch.object(packer, "M03_HANDOVER", historical), zipfile.ZipFile(historical) as handover:
            runtime, packed, _ = prepare(library=library, assets=assets)
            manifest = self.manifest(library)
            self.assert_current_sources(frozen, runtime, packed, manifest)
            for clip_id, clip in runtime["clips"].items():
                record = manifest["clips"][clip_id]
                expected = packed[clip["path"]]
                provenance = record["license"]["source"]
                if provenance.startswith("repository:") and "#" in provenance:
                    archive, entry = provenance.removeprefix("repository:").split("#",1)
                    with zipfile.ZipFile(assets/archive) as z:
                        self.assertEqual(z.read(entry),expected,clip_id)
            for voice in ("cenida", "traves", "largo", "empopada"):
                clip_id = runtime["voices"]["es"][voice]
                clip = runtime["clips"][clip_id]
                self.assertEqual(packed[clip["path"]], handover.read(f"runtime/audio/voice/es/{voice}.ogg"))
                self.assertEqual(clip["license"]["status"], "unverified")

    def test_selected_m03_art_and_voices_match_handover(self):
        graphics = {
            "background_optimized.webp", "boats_ring.webp", "wind_circle.webp", "wind_arrows.webp",
            "layers.json", "hit_zones.json",
        }
        with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(M03_HANDOVER) as handover:
            out = Path(tmp) / "generated"
            runtime, packed, _ = prepare(output=out)
            self.assert_current_sources(ROOT, runtime, packed, self.manifest())
            artwork = out / "missions/m03"
            self.assertEqual({file.name for file in artwork.iterdir()}, graphics)
            for name in graphics:
                self.assertEqual((artwork / name).read_bytes(), handover.read(f"runtime/graphics/{name}"))
        self.assert_m03_history()

    def test_registered_m03_rights_and_recording_revision(self):
        # Test-only registered data changes; do not confer actual license rights
        # or use the alternate fixture OGG in production.
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp) / "checkout"
            shutil.copytree(self.frozen, root)
            lib = root / "app/src/main/audio_library"
            assets = root / "app/src/main/assets"
            mpath = lib / "audio_manifest.json"
            manifest = ai.strict_json(mpath.read_bytes())
            data, pb, ph, rb, rh = ai.registered_inputs(root)
            policy = ai.strict_json(pb)
            refs = ai.strict_json(rb)
            entries = []
            control_path = root / ai.CONTROL_FILE
            control = control_path.read_text(encoding="utf-8")
            cid = "voice.es.cenida"
            historical_hash = policy["source_bindings"][cid]["bytes_sha256"]
            clip = manifest["clips"][cid]
            clip["license"] = {"status":"verified", "identifier":"TEST-ONLY", "source":"synthetic fixture", "notes":"not approved for product", "evidence":"TEST ONLY"}
            historical = root / "design/VELA_M03_HANDOVER_v1.0.0.zip"
            with patch.object(packer, "ROOT", root), patch.object(packer, "M03_HANDOVER", historical):
                for replacement in (False, True):
                    if replacement:
                        # Deliberately different fixture bytes test the mapping,
                        # not the pedagogical correctness of a studio recording.
                        with zipfile.ZipFile(historical) as z:
                            new = z.read("runtime/audio/voice/es/traves.ogg")
                        self.assertNotEqual(ai.digest(new), historical_hash)
                        (lib / "test-m03-replacement.ogg").write_bytes(new)
                        clip["source"] = {"file":"test-m03-replacement.ogg", "sha256":ai.digest(new)}
                    mpath.write_bytes(ai.canonical(manifest))
                    with self.assertRaisesRegex(ValueError, "No approved source inventory"):
                        prepare(library=lib, assets=assets)
                    policy["source_bindings"][cid].update(record_sha256=ai.record_hash(clip), bytes_sha256=clip["source"]["sha256"])
                    entry = {"decision":"TEST ONLY", "policy":policy, "references":refs,
                             "policy_sha256":ai.digest(ai.canonical(policy)), "references_sha256":rh}
                    entries.append(json.loads(json.dumps(entry)))
                    control_path.write_text(control + "\n" + ai.DATA_BEGIN + "\n```json\n" + json.dumps({"schema":1, "entries":entries}) + "\n```\n" + ai.DATA_END + "\n", encoding="utf-8")
                    runtime, packed, _ = prepare(library=lib, assets=assets, output=Path(tmp)/"staged")
                    self.assert_current_sources(root, runtime, packed, manifest)
                    actual = runtime["clips"][cid]
                    self.assertEqual(actual["license"]["status"], "verified")
                    self.assertEqual(actual["sha256"], clip["source"]["sha256"])
                    self.assertEqual(actual["sha256"] == historical_hash, not replacement)
                    if replacement:
                        self.assertEqual(packed[actual["path"]], new)
            # Original historical assertions must remain green after revisions.
            self.assert_m03_history()

    def test_modified_m03_artwork_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            assets = Path(tmp)
            artwork = assets / "missions/m03"
            shutil.copytree(ASSETS / "missions/m03", artwork)
            (artwork / "hit_zones.json").write_text("{}")
            with self.assertRaisesRegex(ValueError, "M03 artwork differs from handover"):
                mission_art(assets)

    def test_unknown_license_incomplete_locale_and_wrong_hash_rejected(self):
        library = self.frozen / "app/src/main/audio_library"
        assets = self.frozen / "app/src/main/assets"
        with patch.object(packer, "ROOT", self.frozen), patch.object(packer, "M03_HANDOVER", self.frozen / "design/VELA_M03_HANDOVER_v1.0.0.zip"):
            def voice(m):
                return m["clips"][m["voices"]["es"]["proa"]]
            def incomplete(m):
                m["active_languages"]=["es","zz"]
                m["voices"]={"es":m["voices"]["es"],"zz":{"proa":m["voices"]["es"]["proa"]}}
            with tempfile.TemporaryDirectory() as tmp:
                m=self.manifest(library)
                voice(m)["license"]={"status":"unverified","identifier":"UNKNOWN","source":"test fixture","notes":"not published"}
                lib=self.stage(tmp,m,library)
                with self.assertRaisesRegex(ValueError,"Release (?:blocked|missing|rights)|Source record not approved|Source manifest differs"):
                    prepare(library=lib,assets=assets,require_licensed=True)
            for mutation, error in [
                (lambda m:voice(m)["source"].update(sha256="0"*64),"(?i)checksum|source record not approved|source manifest differs"),
                (incomplete,"Invalid active locales|Source locales|Source manifest differs"),
                (lambda m:voice(m).update(license={"status":"verified","identifier":"UNKNOWN","source":"test","notes":"test"}),"rights evidence|source record not approved|Source manifest differs"),
            ]:
                with tempfile.TemporaryDirectory() as tmp:
                    m=self.manifest(library);mutation(m);lib=self.stage(tmp,m,library)
                    with self.assertRaisesRegex(ValueError,error):prepare(library=lib,assets=assets)


if __name__=="__main__":unittest.main()
