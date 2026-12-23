"""Regression cases for CI94: failed/broken transfer must not publish evidence."""
import hashlib
import io
import json
import subprocess
import tarfile
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import collect_native_frames as collector


class TransportTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.destination = self.root / "frames"
        self.destination.mkdir()
        image = b"native test fixture bytes"
        self.files = {"frame.png": image,
                      "frame.json": json.dumps({"name": "frame", "sha256": hashlib.sha256(image).hexdigest()}).encode()}
        self.transfers = 0
        self.manifests = 0

    def hashes(self):
        return {name: hashlib.sha256(data).hexdigest() for name, data in self.files.items()}

    def simulate(self, mode):
        def fake(command, **kwargs):
            if command.startswith("sha256sum"):
                self.manifests += 1
                if mode == "manifest_once" and self.manifests == 1:
                    raise subprocess.CalledProcessError(1, command)
                if mode == "manifest_twice":
                    raise subprocess.CalledProcessError(1, command)
                text = "".join(f"{digest}  {name}\n" for name, digest in self.hashes().items())
                if mode == "duplicate_manifest":
                    text += text.splitlines()[0] + "\n"
                return subprocess.CompletedProcess(command, 0, text.encode())
            self.assertEqual(command, "tar -cf - *.png *.json")
            self.transfers += 1
            if mode in ("always_fails", "once_fails", "timeout") and (mode != "once_fails" or self.transfers == 1):
                kwargs["stdout"].write(b"truncated")
                if mode == "timeout":
                    raise subprocess.TimeoutExpired(command, 60)
                raise subprocess.CalledProcessError(1, command)
            with tarfile.open(fileobj=kwargs["stdout"], mode="w") as archive:
                files = dict(self.files)
                if mode == "incomplete" or (mode == "incomplete_once" and self.transfers == 1):
                    files.pop("frame.json")
                if mode == "corrupt":
                    files["frame.png"] += b"!"
                if mode == "unexpected":
                    files["../frame.png"] = b"escape"
                for name, data in files.items():
                    entry = tarfile.TarInfo(name)
                    entry.size = len(data)
                    archive.addfile(entry, io.BytesIO(data))
                if mode == "duplicate_archive":
                    data = files["frame.png"]
                    entry = tarfile.TarInfo("frame.png")
                    entry.size = len(data)
                    archive.addfile(entry, io.BytesIO(data))
            if mode == "mutated":
                self.files["frame.png"] += b"!"
            return subprocess.CompletedProcess(command, 0)
        return patch.object(collector, "remote", side_effect=fake)

    def verify_pass(self, mode, attempts):
        with self.simulate(mode):
            collector.collect(self.destination)
        self.assertEqual(self.transfers, attempts)
        self.assertEqual({p.name: p.read_bytes() for p in self.destination.iterdir()}, self.files)

    def verify_fail(self, mode, attempts):
        with self.simulate(mode):
            with self.assertRaises((ValueError, OSError, subprocess.SubprocessError, tarfile.TarError)):
                collector.collect(self.destination)
        self.assertEqual(self.transfers, attempts)
        self.assertEqual(list(self.destination.iterdir()), [])

    def test_exact_bytes(self): self.verify_pass("ok", 1)
    def test_interrupted_once(self): self.verify_pass("once_fails", 2)
    def test_incomplete_archive_once(self): self.verify_pass("incomplete_once", 2)
    def test_manifest_retry(self): self.verify_pass("manifest_once", 1)
    def test_manifest_permanent_failure(self): self.verify_fail("manifest_twice", 0)
    def test_persistent_interruption(self): self.verify_fail("always_fails", 2)
    def test_timeout_blocks(self): self.verify_fail("timeout", 2)
    def test_incomplete_archive_blocks(self): self.verify_fail("incomplete", 2)
    def test_corruption_blocks(self): self.verify_fail("corrupt", 2)
    def test_source_mutation_blocks(self): self.verify_fail("mutated", 1)
    def test_archive_path_traversal_blocks(self): self.verify_fail("unexpected", 2)
    def test_duplicate_archive_blocks(self): self.verify_fail("duplicate_archive", 2)
    def test_duplicate_manifest_blocks(self): self.verify_fail("duplicate_manifest", 0)
    def test_missing_source_pair_blocks(self):
        del self.files["frame.json"]
        self.verify_fail("ok", 0)
    def test_invalid_original_metadata_blocks(self):
        self.files["frame.json"] = b'{"name":"frame","sha256":"incorrect"}'
        self.verify_fail("ok", 1)
    def test_stale_destination_blocks_without_deleting(self):
        stale = self.destination / "stale.png"
        stale.write_bytes(b"old")
        with self.simulate("ok"):
            with self.assertRaises(ValueError):
                collector.collect(self.destination)
        self.assertEqual(stale.read_bytes(), b"old")
        self.assertEqual(self.transfers, 0)


if __name__ == "__main__":
    unittest.main()
