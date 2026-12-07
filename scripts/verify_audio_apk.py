"""Verify the assembled APK contains exactly the selected sound and artwork."""
import sys, zipfile, json, io
from prepare_audio_assets import prepare, mission_art, ART_PACKS, ASSETS
runtime, packed, pending = prepare()
graphics = mission_art()
with zipfile.ZipFile(sys.argv[1]) as apk:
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
