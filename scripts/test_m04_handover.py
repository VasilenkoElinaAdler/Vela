import hashlib
import io
import json
import math
import unittest
import zipfile
from pathlib import Path


PACKAGE = Path(__file__).resolve().parents[1] / "design/Vela_M04_Final_Integration_Package.zip"
LAYERS = "graphics/Vela_Mission4_Layers.zip"


class M04HandoverTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.package = zipfile.ZipFile(PACKAGE)
        cls.addClassCleanup(cls.package.close)
        cls.layers = zipfile.ZipFile(io.BytesIO(cls.package.read(LAYERS)))
        cls.addClassCleanup(cls.layers.close)
        cls.manifest = json.loads(cls.layers.read("layers/layers.json"))

    def test_graphics_archive_preserves_original_and_layers(self):
        self.assertIsNone(self.package.testzip())
        self.assertIsNone(self.layers.testzip())
        for line in self.package.read("SHA256SUMS.txt").decode("utf-8").splitlines():
            checksum, path = line.split(maxsplit=1)
            self.assertEqual(hashlib.sha256(self.package.read(path)).hexdigest(), checksum, path)
        original = self.layers.read("reference/original.jpeg")
        self.assertEqual(original, self.package.read("reference/original_field.jpeg"))
        self.assertEqual(hashlib.sha256(original).hexdigest(), self.manifest["source_sha256"])
        self.assertEqual(self.manifest["canvas"], [767, 1014])
        self.assertEqual(len(self.manifest["layers"]), 8)
        for layer in self.manifest["layers"].values():
            with self.subTest(file=layer["file"]):
                data = self.layers.read(f"layers/{layer['file']}")
                self.assertEqual(len(data), layer["bytes"])
                self.assertEqual(hashlib.sha256(data).hexdigest(), layer["sha256"])
                self.assertEqual(data[:4], b"RIFF")
                self.assertEqual(data[8:12], b"WEBP")

    def test_d01_original_demo_goal_steering_bounds_leave_field(self):
        hull_x, hull_y = self.manifest["hull_pivot"]
        target_x, target_y = self.manifest["target_center"]
        heading = math.atan2(target_x - hull_x, hull_y - target_y)
        steering = self.manifest["layers"]["steering"]
        left, top = steering["offset"]
        width, height = steering["size"]
        rightmost = max(
            hull_x + math.cos(heading) * (x - hull_x) - math.sin(heading) * (y - hull_y)
            for x in (left, left + width)
            for y in (top, top + height)
        )
        self.assertAlmostEqual(math.degrees(heading), -94.43, places=2)
        self.assertAlmostEqual(rightmost - self.manifest["canvas"][0], 68.35, places=2)

    def test_d02_candidate_right_target_envelope_overlaps_wind(self):
        hull_x, hull_y = self.manifest["hull_pivot"]
        wind_x, wind_y = self.manifest["wind_center"]
        for heading_deg, overlap in [(-25, False), (25, True)]:
            with self.subTest(heading=heading_deg):
                heading = math.radians(heading_deg)
                target_x = hull_x + 400 * math.sin(heading)
                target_y = hull_y - 400 * math.cos(heading)
                distance = math.hypot(target_x - wind_x, target_y - wind_y)
                target_diameter = max(self.manifest["layers"]["target"]["size"])
                wind_diameter = max(self.manifest["layers"]["wind"]["size"])
                self.assertEqual(distance < (target_diameter + wind_diameter) / 2, overlap)
