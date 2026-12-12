#!/usr/bin/env python3
"""Build a minimal, offline asset pack from the selected sound manifest.

Original archives are immutable migration inputs; only selected OGG bytes are
copied to runtime assets. No provider, network access, API key or transcoding.
"""
import argparse
import hashlib
import json
import re
import shutil
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
LIBRARY = ROOT / "app/src/main/audio_library"
TERMS = set("proa popa babor estribor timon foque vela_mayor casco orza botavara mastil".split())
TERMS.update({"cenida", "traves", "largo", "empopada"})
ACTIVE_EVENTS = {"answer.correct", "answer.wrong", "seagull.ups", "seagull.streak", "mission.complete"}
ART_PACKS = {
    "vela_parts_assets_v2.zip": {"boat.webp", "reaction_error.webp", "reaction_streak.webp", "reaction_finish.webp"},
    "vela_parts_side_assets.zip": {"boat_side.webp"},
    "vela_regata_assets.zip": {"regata.webp", "ups.webp"},
}
M03_HANDOVER = ROOT / "design/VELA_M03_HANDOVER_v1.0.0.zip"
M03_GRAPHICS = (
    "background_optimized.webp",
    "boats_ring.webp",
    "wind_circle.webp",
    "wind_arrows.webp",
    "layers.json",
    "hit_zones.json",
)
CATEGORIES = {"voice", "characters", "interface", "feedback", "rewards", "ambience"}
MAX_CLIP_BYTES = 1_000_000
MAX_AUDIO_BYTES = 4_000_000

def require(test, message):
    if not test:
        raise ValueError(message)

def sha(data):
    return hashlib.sha256(data).hexdigest()

def validate_ogg(data, name):
    # Check every complete Ogg page, version, segment lengths and stream framing.
    # Actual MediaPlayer decoding is tested on Android separately.
    require(0 < len(data) <= MAX_CLIP_BYTES, f"Size limit: {name}")
    pos, pages = 0, 0
    while pos < len(data):
        require(pos + 27 <= len(data) and data[pos:pos+4] == b"OggS" and data[pos+4] == 0, f"Invalid Ogg page: {name}")
        count = data[pos+26]
        end = pos + 27 + count
        require(end <= len(data), f"Truncated Ogg lacing: {name}")
        if pages == 0:
            require(data[pos+5] & 2, f"Missing Ogg BOS: {name}")
        last_flags = data[pos+5]
        pos = end + sum(data[pos+27:end])
        require(pos <= len(data), f"Truncated Ogg payload: {name}")
        pages += 1
    require(pages and last_flags & 4, f"Missing Ogg EOS: {name}")

def read_clip(clip, name, library, assets):
    source = clip["source"]
    if set(source) == {"archive", "entry", "sha256"}:
        require(source["archive"] in ART_PACKS, f"Unexpected source archive: {name}")
        require(re.fullmatch(r"[a-z0-9_]+\.ogg", source["entry"]), f"Invalid source entry: {name}")
        with zipfile.ZipFile(assets / source["archive"]) as z:
            require(z.getinfo(source["entry"]).file_size <= MAX_CLIP_BYTES, f"Oversize entry: {name}")
            data = z.read(source["entry"])
        require(sha(data) == source["sha256"], f"Legacy checksum mismatch: {name}")
    elif set(source) == {"file", "sha256"}:
        p = (library / source["file"]).resolve()
        require(library.resolve() in p.parents and p.suffix.lower() == ".ogg" and p.is_file(), f"Missing/unsafe source: {name}")
        require(p.stat().st_size <= MAX_CLIP_BYTES, f"Oversize file: {name}")
        data = p.read_bytes()
        require(sha(data) == source["sha256"], f"Checksum mismatch: {name}")
    else:
        raise ValueError(f"Unknown source descriptor: {name}")
    validate_ogg(data, name)
    return data

def mission_art(assets=ASSETS):
    """Return only the selected runtime artwork that matches the M03 handover."""
    with zipfile.ZipFile(M03_HANDOVER) as handover:
        checksums = {}
        for line in handover.read("SHA256SUMS.txt").decode("utf-8").splitlines():
            digest, entry = line.split(maxsplit=1)
            checksums[entry.removeprefix("./")] = digest
        files = {}
        for name in M03_GRAPHICS:
            path = "missions/m03/" + name
            entry = "runtime/graphics/" + name
            approved = handover.read(entry)
            require(sha(approved) == checksums[entry], f"M03 handover checksum mismatch: {name}")
            data = (assets / path).read_bytes()
            require(data == approved, f"M03 artwork differs from handover: {path}")
            files[path] = data
    return files

def prepare(library=LIBRARY, assets=ASSETS, output=None, require_licensed=False, qa=False):
    require(not (qa and require_licensed), "Release blocked: QA-only voice overlay")
    required_terms = TERMS
    if qa:
        from qa_voice_041 import dictionary, verify
        rows = dictionary(ROOT / "docs/localization/MASTER_DICTIONARY.csv")
        verify(LIBRARY, library, rows)
        required_terms = set(rows)
    graphics = mission_art(assets)
    m = json.loads((library / "audio_manifest.json").read_text(encoding="utf-8"))
    require(m["schema"] == 1 and m["planned_language_count"] == 4, "Unknown audio manifest schema")
    voices, events, clips = m["voices"], m["events"], m["clips"]
    active = m["active_languages"]
    require(active and len(set(active)) == len(active) and len(active) <= 4 and len(voices) <= 4, "Invalid language slots")
    require("es" in active and set(active) <= set(voices), "Spanish baseline missing")
    for lang, words in voices.items():
        require(re.fullmatch(r"[a-z]{2,3}(?:-[a-zA-Z0-9]+)*", lang), f"Invalid language: {lang}")
        require(set(words) <= required_terms, f"Unexpected term IDs: {lang}")
        if lang in active:
            require(set(words) == required_terms, f"Incomplete active language: {lang}")
    require(ACTIVE_EVENTS <= set(events) and all(events[x] is not None for x in ACTIVE_EVENTS), "Required event missing")
    selected = set(x for lang in active for x in voices[lang].values()) | {x for x in events.values() if x is not None}
    require(selected <= set(clips), "Unknown selected clip")
    for lang in active:
        require(all(clips[c]["category"] == "voice" for c in voices[lang].values()), "Non-voice clip mapped as speech")
    require(all(clips[c]["category"] != "voice" for c in events.values() if c is not None), "Voice used as effect")
    out = {}
    pending = []
    packed = {}
    for name in sorted(selected):
        clip = clips[name]
        require(re.fullmatch(r"[a-z0-9_.-]+", name), f"Invalid clip ID: {name}")
        require(clip["category"] in CATEGORIES, f"Unknown audio category: {name}")
        vol = clip["volume"]
        require(type(vol) in (float, int) and 0 <= vol <= 1, f"Volume outside 0..1: {name}")
        rights = clip["license"]
        require(rights["status"] in ("verified", "unverified") and all(isinstance(rights.get(k), str) and rights[k].strip() for k in ("identifier","source","notes")), f"Missing license record: {name}")
        if rights["status"] == "verified":
            require(rights["identifier"].upper() != "UNKNOWN" and bool(rights.get("evidence")), f"Missing rights evidence: {name}")
        else:
            pending.append(name)
        data = read_clip(clip, name, library, assets)
        digest = sha(data)
        path = "audio/clips/" + digest + ".ogg"
        packed[path] = data
        out[name] = {"path":path,"category":clip["category"],"volume":vol,"sha256":digest,"bytes":len(data),"license":rights}
    require(sum(len(x) for x in packed.values()) <= MAX_AUDIO_BYTES, "Selected audio exceeds 4 MB budget")
    if require_licensed:
        require(not pending, "Release blocked by unverified audio rights: " + ", ".join(pending))
    runtime = {"schema":1,"active_languages":active,"voices":{lang:voices[lang] for lang in active},"events":events,"clips":out}
    if output is not None:
        output = output.resolve()
        require(output != ROOT.resolve() and output != library.resolve() and output != assets.resolve(), "Refusing to overwrite source")
        # Only a marked generated directory may be replaced.
        if output.exists():
            require((output / ".vela-generated").exists() or not any(output.iterdir()), f"Refusing to overwrite {output}")
            shutil.rmtree(output)
        output.mkdir(parents=True)
        (output / ".vela-generated").write_text("generated; do not edit\n")
        for archive, names in ART_PACKS.items():
            with zipfile.ZipFile(assets / archive) as src, zipfile.ZipFile(output / archive, "w", zipfile.ZIP_DEFLATED) as dst:
                require(names <= set(src.namelist()), f"Missing artwork: {archive}")
                for name in sorted(names):
                    data = src.read(name)
                    require(data[:4] == b"RIFF" and data[8:12] == b"WEBP", f"Invalid WebP: {name}")
                    dst.writestr(name, data)
        for files in (graphics, packed):
            for path, data in files.items():
                p = output / path
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_bytes(data)
        (output / "audio/audio_manifest.json").write_text(json.dumps(runtime, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"Audio: {len(out)} selected clip IDs, {len(packed)} unique OGG files, {sum(len(x) for x in packed.values())} bytes; {len(pending)} unverified rights (preview only)")
    return runtime, packed, pending

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--output", type=Path)
    p.add_argument("--require-licensed", action="store_true")
    p.add_argument("--qa-library", type=Path)
    args = p.parse_args()
    prepare(library=args.qa_library or LIBRARY, output=args.output, require_licensed=args.require_licensed, qa=args.qa_library is not None)
