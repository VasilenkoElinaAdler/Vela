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
import tempfile
import os
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
LIBRARY = ROOT / "app/src/main/audio_library"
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
        relative=Path(source["file"])
        require(not relative.is_absolute() and ".." not in relative.parts and "\\" not in source["file"], f"Missing/unsafe source: {name}")
        p = (library / relative).resolve()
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

def verify_staged(assets,output,runtime,packed):
    """Verify exactly the selected output and original artwork, no extra files."""
    output=Path(output);graphics=mission_art(assets)
    expected={'.vela-generated','audio/audio_manifest.json',*ART_PACKS,*graphics,*packed}
    actual={str(x.relative_to(output)) for x in output.rglob('*') if x.is_file()}
    require(actual==expected,'Unexpected staged asset: '+str(sorted(actual^expected)))
    require(json.loads((output/'audio/audio_manifest.json').read_text(encoding='utf-8'))==runtime,'Staged runtime manifest differs')
    for path,b in {**graphics,**packed}.items():require((output/path).read_bytes()==b,'Changed staged asset: '+path)
    for archive,names in ART_PACKS.items():
        with zipfile.ZipFile(assets/archive) as src,zipfile.ZipFile(output/archive) as dst:
            require(set(dst.namelist())==names and len(dst.namelist())==len(names),'Unexpected staged archive')
            for name in names:require(src.read(name)==dst.read(name),'Changed staged artwork: '+name)
    return runtime


def stage_assets(assets,output,runtime,packed):
    """The single production staging path. Retain all original artwork checks."""
    requested=Path(output).absolute();output=requested.resolve();root=ROOT.resolve()
    require(requested==output and output not in root.parents and output!=root and (root not in output.parents or output==root/"app/build/generated/velaAssets"), "Refusing to overwrite source or symlink")
    if output.exists():
        require(output.is_dir() and ((output / ".vela-generated").is_file() or not any(output.iterdir())), f"Refusing to overwrite {output}")
    graphics=mission_art(assets);output.parent.mkdir(parents=True,exist_ok=True)
    temp=Path(tempfile.mkdtemp(prefix=".vela-stage-",dir=output.parent))
    try:
        (temp/".vela-generated").write_text("generated; do not edit\n")
        for archive,names in ART_PACKS.items():
            with zipfile.ZipFile(assets/archive) as src,zipfile.ZipFile(temp/archive,"w",zipfile.ZIP_DEFLATED) as dst:
                require(names<=set(src.namelist()), f"Missing artwork: {archive}")
                for name in sorted(names):
                    data=src.read(name);require(data[:4]==b"RIFF" and data[8:12]==b"WEBP",f"Invalid WebP: {name}");dst.writestr(name,data)
        for files in (graphics,packed):
            for path,data in files.items():
                p=temp/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)
        (temp/"audio/audio_manifest.json").write_text(json.dumps(runtime,ensure_ascii=False,indent=2),encoding="utf-8")
        verify_staged(assets,temp,runtime,packed)
        if output.exists():shutil.rmtree(output)
        os.rename(temp,output)
    finally:
        if temp.exists():shutil.rmtree(temp)


def prepare(library=LIBRARY, assets=ASSETS, output=None, require_licensed=False, qa=False, oracle_output=None):
    import audio_inventory as inventory
    require(not (qa and require_licensed), "Release blocked: QA-only voice overlay")
    library=Path(library);assets=Path(assets)
    mission_art(assets)  # Preserve source art validation even without staging.
    if qa:
        from qa_voice_041 import _verify
        runtime,packed,planned,manifest,prov,prov_sha=_verify(LIBRARY,library)
    else:
        manifest=inventory.strict_json((library/"audio_manifest.json").read_bytes())
        planned=inventory.registered_plan(ROOT,manifest,"release" if require_licensed else "preview")
        runtime,packed,evidence=inventory.build(planned,manifest,library,assets)
        prov=inventory.canonical(evidence);prov_sha=inventory.digest(prov)
    pending=[cid for cid,clip in runtime["clips"].items() if clip["license"]["status"]!="verified"]
    if output is not None:stage_assets(assets,output,runtime,packed)
    if oracle_output is not None:
        from audio_android_oracle import expected_android
        target=Path(oracle_output).resolve();expected_dir=ROOT/"app/build/generated/velaAudioTestAssets"
        require(target==expected_dir or (ROOT not in target.parents and target!=ROOT and target not in ROOT.parents),"Test oracle must be outside source and production assets")
        if output is not None:require(target!=Path(output).resolve() and Path(output).resolve() not in target.parents,"Test oracle cannot enter production assets")
        oracle=expected_android(planned,manifest,LIBRARY if qa else library,assets,prov,prov_sha)
        target.mkdir(parents=True,exist_ok=True);(target/"audio-expected.json").write_bytes(inventory.canonical(oracle)+b"\n")
    print(f"Audio: {len(runtime['clips'])} selected clip IDs, {len(packed)} unique OGG files, {sum(len(x) for x in packed.values())} bytes; {len(pending)} unverified rights (preview only)")
    return runtime,packed,pending

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument("--output",type=Path);p.add_argument("--require-licensed",action="store_true");p.add_argument("--qa-library",type=Path);p.add_argument("--oracle-output",type=Path);args=p.parse_args()
    prepare(library=args.qa_library or LIBRARY,output=args.output,require_licensed=args.require_licensed,qa=args.qa_library is not None,oracle_output=args.oracle_output)
