"""Atomically collect exact native evidence; retry transport, never instrumentation."""
import hashlib
import json
import re
import subprocess
import sys
import tarfile
import tempfile
from pathlib import Path

from native_adb_session import load_session, run_remote

REMOTE = "/data/local/tmp/vela-c00-diag"
NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.-]*\.(?:png|json)\Z")
LINE = re.compile(r"([0-9a-f]{64})[ \t]+\*?([A-Za-z0-9][A-Za-z0-9_.-]*\.(?:png|json))\Z")
ERRORS = (subprocess.SubprocessError, OSError, tarfile.TarError, ValueError)


def remote(command, **kwargs):
    # Shell v2 without a PTY preserves binary stdout and the remote exit status.
    return run_remote(load_session(), f"cd {REMOTE} && {command}", **kwargs)


def manifest():
    # The source snapshot must be complete, not inferred from received files.
    result = {}
    raw = remote("sha256sum *.png *.json", stdout=subprocess.PIPE, timeout=30).stdout
    for line in raw.decode("ascii").splitlines():
        m = LINE.fullmatch(line)
        if not m or m[2] in result:
            raise ValueError(f"Invalid source manifest: {line!r}")
        result[m[2]] = m[1]
    if not result or {n[:-4] for n in result if n.endswith(".png")} != {
            n[:-5] for n in result if n.endswith(".json")}:
        raise ValueError("Source frame pairs incomplete")
    return result


def snapshot():
    # A transport error during a manifest read may be transient as well.
    for attempt in (1, 2):
        try:
            return manifest()
        except (subprocess.SubprocessError, OSError) as exc:
            print(f"Source manifest transport attempt {attempt} failed: {exc}", file=sys.stderr)
            if attempt == 2:
                raise


def unpack_verified(archive, target, expected):
    seen = set()
    with tarfile.open(archive, "r:") as stream:
        for member in stream:
            name = member.name.removeprefix("./")
            if not member.isfile() or not NAME.fullmatch(name) or name in seen or name not in expected:
                raise ValueError(f"Unexpected archive member: {member.name}")
            data = stream.extractfile(member).read()
            if hashlib.sha256(data).hexdigest() != expected[name]:
                raise ValueError(f"Transfer digest mismatch: {name}")
            (target / name).write_bytes(data)
            seen.add(name)
    if seen != set(expected):
        raise ValueError("Incomplete streamed archive")


def verify_original_pairs(target, expected):
    for name in expected:
        if name.endswith(".png"):
            meta = json.loads((target / (name[:-4] + ".json")).read_text())
            if not isinstance(meta, dict) or meta.get("name") != name[:-4] or meta.get("sha256") != expected[name]:
                raise ValueError(f"Original frame metadata mismatch: {name}")


def collect(destination):
    destination = Path(destination)
    if destination.exists() and (not destination.is_dir() or any(destination.iterdir())):
        raise ValueError("Destination must be an empty directory or absent")
    expected = snapshot()
    digest = hashlib.sha256(json.dumps(expected, sort_keys=True).encode()).hexdigest()
    print(f"Source evidence: {len(expected)} files; manifest sha256={digest}", flush=True)
    with tempfile.TemporaryDirectory(dir=destination.parent) as temp:
        temp = Path(temp)
        for attempt in (1, 2):
            archive = temp / "frames.tar"
            stage = temp / f"attempt-{attempt}"
            stage.mkdir()
            try:
                with archive.open("wb") as out:
                    remote("tar -cf - *.png *.json", stdout=out, timeout=60)
                unpack_verified(archive, stage, expected)
            except ERRORS as exc:
                print(f"Transport attempt {attempt} failed: {exc}", file=sys.stderr, flush=True)
                if snapshot() != expected:
                    raise ValueError("Source evidence changed during transport") from exc
                if attempt == 2:
                    raise
                continue
            if snapshot() != expected:
                raise ValueError("Source evidence changed during transport")
            # Validate original PNG↔JSON identity; no metadata is rewritten.
            verify_original_pairs(stage, expected)
            if destination.exists():
                destination.rmdir()
            stage.rename(destination)
            print(f"Verified {len(expected)} exact source files; transport attempt {attempt}", flush=True)
            return


if __name__ == "__main__":
    collect(sys.argv[1])
