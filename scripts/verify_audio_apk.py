"""Verify the assembled APK contains exactly the selected sound and artwork."""
import argparse, zipfile, json, io
from pathlib import Path
from prepare_audio_assets import prepare, mission_art, ART_PACKS, ASSETS, LIBRARY
p = argparse.ArgumentParser()
p.add_argument("apk")
p.add_argument("--qa-library", type=Path)
args = p.parse_args()
runtime, packed, pending = prepare(library=args.qa_library or LIBRARY, qa=args.qa_library is not None)
graphics = mission_art()
with zipfile.ZipFile(args.apk) as apk:
    names=set(apk.namelist())
    actual={x for x in names if x.startswith("assets/audio/clips/") and not x.endswith("/")}
    assert actual=={"assets/"+x for x in packed}, (actual,packed.keys())
    assert json.loads(apk.read("assets/audio/audio_manifest.json"))==runtime
    for name,data in packed.items():
        assert apk.read("assets/"+name)==data, name
    for archive,items in ART_PACKS.items():
        with zipfile.ZipFile(io.BytesIO(apk.read("assets/"+archive))) as z, zipfile.ZipFile(ASSETS/archive) as src:
            assert set(z.namelist())==items
            for item in items: assert z.read(item)==src.read(item),item
    actual_graphics = {name for name in names if name.startswith("assets/missions/") and not name.endswith("/")}
    assert actual_graphics == {"assets/" + path for path in graphics}
    for path, data in graphics.items():
        assert apk.read("assets/" + path) == data, path
    assert "assets/vela_parts_assets.zip" not in names
print("APK audio verified: selected bytes only; all approved artwork bytes unchanged; licenses pending:",len(pending))
