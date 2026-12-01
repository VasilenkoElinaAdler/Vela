import copy
import hashlib
import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from prepare_audio_assets import ASSETS, LIBRARY, ART_PACKS, prepare

class AudioAssetsTest(unittest.TestCase):
    def manifest(self):
        return json.loads((LIBRARY / "audio_manifest.json").read_text())

    def stage(self, tmp, m):
        library = Path(tmp) / "library"
        library.mkdir()
        (library / "audio_manifest.json").write_text(json.dumps(m))
        return library

    def test_selected_original_bytes_and_images(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "generated"
            runtime, packed, pending = prepare(output=out)
            m = self.manifest()
            for clip_id, clip in runtime["clips"].items():
                src = m["clips"][clip_id]["source"]
                with zipfile.ZipFile(ASSETS / src["archive"]) as z:
                    self.assertEqual(z.read(src["entry"]), packed[clip["path"]])
            for archive, names in ART_PACKS.items():
                with zipfile.ZipFile(ASSETS / archive) as src, zipfile.ZipFile(out / archive) as dst:
                    self.assertEqual(set(dst.namelist()), names)
                    for n in names:
                        self.assertEqual(src.read(n),dst.read(n))
            self.assertEqual(len(packed),14)
            self.assertEqual(len(pending),15)
            self.assertEqual(set(x.name for x in (out/"audio/clips").iterdir()),{Path(x).name for x in packed})
            self.assertFalse((out/"vela_parts_assets.zip").exists())

    def test_replace_one_event_without_changing_other_event_or_code(self):
        original, _, _ = prepare()
        m = self.manifest()
        with tempfile.TemporaryDirectory() as tmp:
            lib=self.stage(tmp,m)
            # Synthetic fixture reuses a known existing OGG; never publish it as a new approved sound.
            with zipfile.ZipFile(ASSETS/"vela_parts_assets_v2.zip") as z:
                new=z.read("finish.ogg")
            (lib/"test.ogg").write_bytes(new)
            m["clips"]["fixture.replacement"]={"source":{"file":"test.ogg","sha256":hashlib.sha256(new).hexdigest()},
                "category":"characters","volume":0.8,"license":{"status":"unverified","identifier":"UNKNOWN","source":"test fixture","notes":"not published"}}
            m["events"]["seagull.ups"]="fixture.replacement"
            (lib/"audio_manifest.json").write_text(json.dumps(m))
            (lib/"unselected.ogg").write_bytes(b"not audio; must not be packed")
            updated, packed, _=prepare(library=lib)
            self.assertEqual(original["voices"],updated["voices"])
            for key, value in original["events"].items():
                if key!="seagull.ups": self.assertEqual(value,updated["events"][key])
            self.assertEqual(updated["events"]["seagull.ups"],"fixture.replacement")
            self.assertEqual(updated["clips"]["fixture.replacement"]["sha256"],hashlib.sha256(new).hexdigest())

    def test_unknown_license_incomplete_locale_and_wrong_hash_rejected(self):
        with self.assertRaisesRegex(ValueError,"Release blocked"):
            prepare(require_licensed=True)
        for mutation, error in [
            (lambda m:m["clips"]["voice.es.proa"]["source"].update(sha256="0"*64),"checksum"),
            (lambda m:(m["active_languages"].append("en"),m["voices"].update(en={"proa":"voice.es.proa"})),"Incomplete"),
            (lambda m:m["clips"]["voice.es.proa"].update(license={"status":"verified","identifier":"UNKNOWN","source":"test","notes":"test"}),"rights evidence"),
        ]:
            with tempfile.TemporaryDirectory() as tmp:
                m=self.manifest();mutation(m);lib=self.stage(tmp,m)
                with self.assertRaisesRegex(ValueError,error):prepare(library=lib)

if __name__=="__main__":unittest.main()
