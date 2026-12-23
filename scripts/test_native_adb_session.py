"""CI95 regression: real device-offline states require bounded reconnect and boot identity."""
import os
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch, call

import native_adb_session as adb

SERIAL = "emulator-5554"
BOOT = "12345678-1111-2222-3333-123456789abc"
SESSION = {"serial": SERIAL, "boot_id": BOOT}


class SessionTest(unittest.TestCase):
    def test_existing_online_session(self):
        with patch.object(adb, "devices", return_value={SERIAL:"device"}), patch.object(adb,"boot_id",return_value=BOOT), patch.object(adb,"host") as host:
            adb.ensure_ready(SESSION)
            host.assert_not_called()

    def test_offline_then_reconnect_same_boot(self):
        states = [{SERIAL:"offline"}, {SERIAL:"offline"}, {SERIAL:"offline"},
                  {SERIAL:"offline"}, {SERIAL:"device"}]
        with patch.object(adb,"devices",side_effect=states), patch.object(adb,"boot_id",return_value=BOOT), patch.object(adb,"host") as host, patch.object(adb.time,"sleep") as sleep:
            adb.ensure_ready(SESSION)
            self.assertEqual(host.call_args_list, [call("reconnect","offline"),call("-s",SERIAL,"wait-for-device",timeout=8)]*2)
            sleep.assert_called_once_with(2)

    def test_disappeared_device_can_return(self):
        with patch.object(adb,"devices",side_effect=[{}, {}, {SERIAL:"device"}]), patch.object(adb,"boot_id",return_value=BOOT), patch.object(adb,"host") as host:
            adb.ensure_ready(SESSION)
            host.assert_any_call("reconnect","offline")

    def test_persistent_offline_fails_closed(self):
        with patch.object(adb,"devices",return_value={SERIAL:"offline"}), patch.object(adb,"host") as host, patch.object(adb.time,"sleep"):
            with self.assertRaisesRegex(ValueError,"did not recover"):
                adb.ensure_ready(SESSION)
            self.assertEqual(host.call_count,10)

    def test_changed_boot_fails_even_after_reconnect(self):
        with patch.object(adb,"devices",side_effect=[{SERIAL:"offline"},{SERIAL:"offline"},{SERIAL:"device"}]), patch.object(adb,"boot_id",return_value="aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"), patch.object(adb,"host"):
            with self.assertRaisesRegex(ValueError,"boot changed"):
                adb.ensure_ready(SESSION)

    def test_wrong_device_fails_without_reconnect(self):
        with patch.object(adb,"devices",return_value={"emulator-5556":"device"}), patch.object(adb,"host") as host:
            with self.assertRaisesRegex(ValueError,"Unexpected attached"):
                adb.ensure_ready(SESSION)
            host.assert_not_called()

    def test_stream_error_recovers_connection_without_repeating_command(self):
        err = subprocess.CalledProcessError(255, ["adb"])
        with patch.object(adb,"ensure_ready") as ready, patch.object(adb.subprocess,"run",side_effect=err) as run:
            with self.assertRaises(subprocess.CalledProcessError):
                adb.run_remote(SESSION,"tar -cf - *.png *.json",timeout=60)
            self.assertEqual(ready.call_count,2)
            run.assert_called_once_with(["adb","-s",SERIAL,"shell","-T","tar -cf - *.png *.json"],check=True,timeout=60)

    def test_capture_before_instrumentation_and_refuse_overwrite(self):
        with tempfile.TemporaryDirectory() as t, patch.dict(os.environ,{"GITHUB_ACTIONS":"true"}), patch.object(adb,"devices",return_value={SERIAL:"device"}), patch.object(adb,"boot_id",return_value=BOOT):
            p=Path(t)/"session.json"
            adb.prepare(p)
            with patch.dict(os.environ,{"VELA_NATIVE_SESSION":str(p)}):
                self.assertEqual(adb.load_session(),SESSION)
            with self.assertRaises(FileExistsError):
                adb.prepare(p)

    def test_reject_outside_ci(self):
        with patch.dict(os.environ,{"GITHUB_ACTIONS":"false"}):
            with self.assertRaisesRegex(ValueError,"restricted"):
                adb.load_session()


if __name__ == "__main__":
    unittest.main()
