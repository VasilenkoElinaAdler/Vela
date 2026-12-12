#!/usr/bin/env python3
"""Decision 040: compare actual resource packs with the approved dictionary.
Aliases preserve old technical keys; planned line layouts cannot alter wording.
This is a source test, not evidence of runtime text fit or release readiness.
"""
import csv
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LANGS = ("es", "en", "fr", "ru")
ALIASES = {
    "title": "app_name", "regata_locked": "regata", "mission_failed": "parts_no_lives",
    "finish": "mission_view_result", "retry": "parts_practice",
    "progress_attempt_stars": "progress_tasks", "parts_title": "mission_top_title",
}
LAYOUTS = {"mission_restart_confirm", "save_error", "parts_asset_error",
           "mission_prerequisite", "m05_title", "m06_title", "m06_question"}

def decoded(text):
    return (text or "").replace(r"\n", "\n").replace(r"\'", "'").replace(r'\"', '"')

with (ROOT / "docs/localization/MASTER_DICTIONARY.csv").open(encoding="utf-8", newline="") as f:
    rows = list(csv.DictReader(f))
assert len(rows) == 96 and {int(r["row"]) for r in rows} == set(range(1,99)) - {39,40}
assert all(r["status"] == "approved" for r in rows)
assert len({r["resource_id"] for r in rows}) == len(rows)
canonical = {r["resource_id"]: r for r in rows if not r["runtime_use"].startswith("reference_only")}

for lang in LANGS:
    directory = ROOT / "app/src/main/res" / ("values" if lang == "es" else "values-" + lang)
    elements = ET.parse(directory / "strings.xml").getroot().findall("string")
    actual = {e.attrib["name"]: decoded(e.text) for e in elements}
    assert len(actual) == len(elements), (lang, "duplicate resources")
    expected = {key: row[lang] for key, row in canonical.items()}
    for key, original in ALIASES.items():
        expected[key] = expected[original]
    expected["m04_steer_prompt"] = expected["m04_steer_move"] + "\n" + expected["m04_steer_target"]
    for key in LAYOUTS:
        variant = "layout_" + key
        assert actual.get(variant, "").replace("\n", " ") == expected[key], (lang, variant, "changed wording")
    assert set(actual) == set(expected) | {"layout_" + key for key in LAYOUTS}, (
        lang, "missing or extra resources", set(expected)-set(actual), set(actual)-set(expected))
    for key, value in expected.items():
        assert actual[key] == value, (lang, key, value, actual[key])
    print(f"{lang}: {len(canonical)} approved runtime entries, {len(ALIASES)+1} aliases, {len(LAYOUTS)} explicit layouts PASS")
print("Decision 040 resource parity PASS; runtime layout/audio/locale acceptance not inferred.")
