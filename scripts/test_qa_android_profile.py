"""CI #68: boot readiness before disabling network; never skip or retry Android tests."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("run_qa_android_profile.sh").resolve()

ADB = r'''#!/usr/bin/env bash
echo "$*" >> "$CALLS"
if [[ "$*" == "shell getprop sys.boot_completed" ]]; then echo 1
elif [[ "$*" == "shell service check phone" ]]; then
    count=$(cat "$COUNTER" 2>/dev/null || echo 0)
    count=$((count+1))
    echo "$count" > "$COUNTER"
    if [[ "$MODE" == missing || "$count" -lt 3 ]]; then echo 'Service phone: not found'
    else echo 'Service phone: found'; fi
elif [[ "$*" == "shell service check wifi" ]]; then echo 'Service wifi: found'
elif [[ "$*" == "shell svc wifi disable" || "$*" == "shell svc data disable" ]]; then
    count=$(cat "$COUNTER" 2>/dev/null || echo 0)
    [[ "$MODE" != missing && "$count" -ge 3 ]] || exit 20
fi
'''
class ReadinessTest(unittest.TestCase):
    def exercise(self, mode):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            binpath = root / "bin"
            binpath.mkdir()
            for name, body in {"adb": ADB,
                "sleep": "#!/usr/bin/env bash\nexit 0\n",
                "gradle": '#!/usr/bin/env bash\necho "gradle $*" >> "$CALLS"\n'}.items():
                p = binpath / name
                p.write_text(body)
                p.chmod(0o755)
            calls = root / "calls"
            env = dict(os.environ, PATH=str(binpath) + os.pathsep + os.environ["PATH"],
                       MODE=mode, CALLS=str(calls), COUNTER=str(root/"counter"))
            result = subprocess.run(["bash", str(SCRIPT), "default", "incompatible"],
                cwd=root, env=env, capture_output=True, text=True, timeout=30)
            return result, calls.read_text().splitlines()

    def test_waits_until_services_ready_before_offline_and_instrumentation(self):
        result, calls = self.exercise("delayed")
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        self.assertEqual(3, calls.count("shell service check phone"))
        self.assertLess(calls.index("shell service check wifi"), calls.index("shell svc wifi disable"))
        self.assertLess(calls.index("shell svc wifi disable"), calls.index("shell svc data disable"))
        runs = [line for line in calls if line.startswith("gradle ")]
        self.assertEqual(["gradle --no-daemon :app:connectedDebugAndroidTest --rerun"], runs)

    def test_missing_service_fails_closed_without_running_instrumentation(self):
        result, calls = self.exercise("missing")
        self.assertEqual(20, result.returncode)
        self.assertEqual(30, calls.count("shell service check phone"))
        self.assertNotIn("shell svc wifi disable", calls)
        self.assertNotIn("shell svc data disable", calls)
        self.assertFalse(any(line.startswith("gradle ") for line in calls))

if __name__ == "__main__":
    unittest.main()
