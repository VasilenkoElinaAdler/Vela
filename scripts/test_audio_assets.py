import hashlib
import json
import shutil
import tempfile
import unittest
import zipfile
from pathlib import Path
from prepare_audio_assets import ASSETS, LIBRARY, ART_PACKS, M03_HANDOVER, prepare, mission_art, stage_assets
import audio_inventory as ai

class AudioAssetsTest(unittest.TestCase):
    def manifest(self):
        return json.loads((LIBRARY / "audio_manifest.json").read_text())

    def stage(self, tmp, m):
        library = Path(tmp) / "library"
        shutil.copytree(LIBRARY, library)
        (library / "audio_manifest.json").write_text(json.dumps(m))
        return library

    def test_selected_original_bytes_and_images(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "generated"
            runtime, packed, pending = prepare(output=out)
            m = self.manifest()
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
                provenance = record["license"]["source"]
                if provenance.startswith("repository:") and "#" in provenance:
                    archive, entry = provenance.removeprefix("repository:").split("#",1)
                    with zipfile.ZipFile(ASSETS/archive) as z:
                        self.assertEqual(z.read(entry),expected,clip_id)
            for archive, names in ART_PACKS.items():
                with zipfile.ZipFile(ASSETS / archive) as src, zipfile.ZipFile(out / archive) as dst:
                    self.assertEqual(set(dst.namelist()), names)
                    for n in names:
                        self.assertEqual(src.read(n),dst.read(n))
            self.assertEqual(len(packed),len({x["sha256"] for x in runtime["clips"].values()}))
            self.assertEqual(set(x.name for x in (out/"audio/clips").iterdir()),{Path(x).name for x in packed})
            self.assertFalse((out/"vela_parts_assets.zip").exists())

    def test_replace_one_event_without_changing_other_event_or_code(self):
        original, _, _ = prepare()
        m = self.manifest()
        with tempfile.TemporaryDirectory() as tmp:
            lib=self.stage(tmp,m)
            out=Path(tmp)/"generated"
            # Synthetic fixture reuses a known existing OGG; never publish it as a new approved sound.
            with zipfile.ZipFile(ASSETS/"vela_parts_assets_v2.zip") as z:
                new=z.read("finish.ogg")
            (lib/"test.ogg").write_bytes(new)
            m["clips"]["fixture.replacement"]={"source":{"file":"test.ogg","sha256":hashlib.sha256(new).hexdigest()},
                "category":"characters","volume":0.8,"license":{"status":"unverified","identifier":"UNKNOWN","source":"test fixture","notes":"not published"}}
            m["events"]["seagull.ups"]="fixture.replacement"
            (lib/"audio_manifest.json").write_text(json.dumps(m))
            (lib/"unselected.ogg").write_bytes(b"not audio; must not be packed")
            # A candidate manifest cannot approve itself. The production path must reject it.
            with self.assertRaisesRegex(ValueError,"Event map differs from policy|Source manifest differs"):
                prepare(library=lib,output=out)
            # Independently simulated approved data revision, for this test only.
            data,pb,_,rb,rh=ai.registered_inputs(Path(__file__).resolve().parents[1])
            policy=ai.strict_json(pb);policy["events"]=m["events"]
            c=m["clips"]["fixture.replacement"]
            policy["source_bindings"]["fixture.replacement"]={"record_sha256":ai.record_hash(c),"bytes_sha256":c["source"]["sha256"]}
            new_policy=ai.canonical(policy)
            planned=ai.plan(data,new_policy,ai.digest(new_policy),rb,rh,m,"preview")
            updated,packed,_=ai.build(planned,m,lib,ASSETS)
            stage_assets(ASSETS,out,updated,packed)
            self.assertEqual(original["voices"],updated["voices"])
            for key, value in original["events"].items():
                if key!="seagull.ups": self.assertEqual(value,updated["events"][key])
            self.assertEqual(updated["events"]["seagull.ups"],"fixture.replacement")
            self.assertEqual(updated["clips"]["fixture.replacement"]["sha256"],hashlib.sha256(new).hexdigest())
            self.assertFalse((out/"unselected.ogg").exists())
            self.assertEqual({x.name for x in (out/"audio/clips").iterdir()},{Path(x).name for x in packed})

    def test_selected_m03_art_and_voices_match_handover(self):
        graphics = {
            "background_optimized.webp", "boats_ring.webp", "wind_circle.webp", "wind_arrows.webp",
            "layers.json", "hit_zones.json",
        }
        with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(M03_HANDOVER) as handover:
            out = Path(tmp) / "generated"
            runtime, packed, _ = prepare(output=out)
            artwork = out / "missions/m03"
            self.assertEqual({file.name for file in artwork.iterdir()}, graphics)
            for name in graphics:
                self.assertEqual((artwork / name).read_bytes(), handover.read(f"runtime/graphics/{name}"))
            for voice in ("cenida", "traves", "largo", "empopada"):
                clip_id = runtime["voices"]["es"][voice]
                clip = runtime["clips"][clip_id]
                self.assertEqual(packed[clip["path"]], handover.read(f"runtime/audio/voice/es/{voice}.ogg"))
                self.assertEqual(clip["license"]["status"], "unverified")

    def test_modified_m03_artwork_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            assets = Path(tmp)
            artwork = assets / "missions/m03"
            shutil.copytree(ASSETS / "missions/m03", artwork)
            (artwork / "hit_zones.json").write_text("{}")
            with self.assertRaisesRegex(ValueError, "M03 artwork differs from handover"):
                mission_art(assets)

    def test_unknown_license_incomplete_locale_and_wrong_hash_rejected(self):
        def voice(m):
            return m["clips"][m["voices"]["es"]["proa"]]
        def incomplete(m):
            m["active_languages"]=["es","zz"]
            m["voices"]={"es":m["voices"]["es"],"zz":{"proa":m["voices"]["es"]["proa"]}}
        with tempfile.TemporaryDirectory() as tmp:
            m=self.manifest()
            voice(m)["license"]={"status":"unverified","identifier":"UNKNOWN","source":"test fixture","notes":"not published"}
            lib=self.stage(tmp,m)
            with self.assertRaisesRegex(ValueError,"Release (?:blocked|missing|rights)|Source record not approved|Source manifest differs"):
                prepare(library=lib,require_licensed=True)
        for mutation, error in [
            (lambda m:voice(m)["source"].update(sha256="0"*64),"(?i)checksum|source record not approved|source manifest differs"),
            (incomplete,"Invalid active locales|Source locales|Source manifest differs"),
            (lambda m:voice(m).update(license={"status":"verified","identifier":"UNKNOWN","source":"test","notes":"test"}),"rights evidence|source record not approved|Source manifest differs"),
        ]:
            with tempfile.TemporaryDirectory() as tmp:
                m=self.manifest();mutation(m);lib=self.stage(tmp,m)
                with self.assertRaisesRegex(ValueError,error):prepare(library=lib)

if __name__=="__main__":unittest.main()
