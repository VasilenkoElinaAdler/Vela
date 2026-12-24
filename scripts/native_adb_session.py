"""Bounded recovery of a dedicated CI emulator transport; never reboot or rerun tests."""
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

SERIAL = re.compile(r"emulator-[0-9]+\Z")
BOOT = re.compile(r"[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\Z")
BOOT_COMMAND = "cat /proc/sys/kernel/random/boot_id"
TRANSIENT = (subprocess.SubprocessError, OSError)


def host(*args, timeout=5):
    return subprocess.run(["adb", *args], check=True, capture_output=True,
                          text=True, timeout=timeout).stdout.strip()


def devices():
    rows = host("devices").splitlines()
    if not rows or rows[0] != "List of devices attached":
        raise ValueError(f"Unrecognized ADB device list: {rows!r}")
    result = {}
    for row in rows[1:]:
        parts = row.split()
        if len(parts) != 2 or parts[0] in result:
            raise ValueError(f"Unexpected ADB device row: {row!r}")
        result[parts[0]] = parts[1]
    return result


def boot_id(serial):
    value = host("-s", serial, "shell", "-T", BOOT_COMMAND)
    if not BOOT.fullmatch(value):
        raise ValueError("Invalid Android kernel boot ID")
    return value


def validate(session):
    if (not isinstance(session, dict) or set(session) != {"serial", "boot_id"}
            or not isinstance(session["serial"], str) or not SERIAL.fullmatch(session["serial"])
            or not isinstance(session["boot_id"], str) or not BOOT.fullmatch(session["boot_id"])):
        raise ValueError("Invalid native ADB session identity")
    return session


def prepare(path):
    if not os.environ.get("GITHUB_ACTIONS") == "true":
        raise ValueError("Session capture is restricted to CI emulators")
    attached = devices()
    if len(attached) != 1:
        raise ValueError("Exactly one dedicated CI emulator is required")
    serial, state = next(iter(attached.items()))
    if not SERIAL.fullmatch(serial) or state != "device":
        raise ValueError("Dedicated CI emulator not online before instrumentation")
    session = validate({"serial": serial, "boot_id": boot_id(serial)})
    with Path(path).open("x") as f:
        json.dump(session, f)
        f.write("\n")
    print(f"Native emulator identity recorded: {serial}, boot {session['boot_id']}", flush=True)


def ready(session):
    """False on lost transport, raise on changed device/boot or ambiguous identity."""
    serial = session["serial"]
    try:
        attached = devices()
        if set(attached) - {serial}:
            raise ValueError("Unexpected attached device; refusing ADB recovery")
        if attached.get(serial) != "device":
            return False
        actual = boot_id(serial)
        if actual != session["boot_id"]:
            raise ValueError("Emulator boot changed since instrumentation; evidence rejected")
        return True
    except TRANSIENT:
        return False


def ensure_ready(session, attempts=5):
    """Only transport reconnect, never restart an emulator or touch app/data."""
    validate(session)
    if ready(session):
        return
    serial = session["serial"]
    for i in range(1, attempts + 1):
        print(f"ADB recovery {i}/{attempts}: {serial} not ready", file=sys.stderr, flush=True)
        try:
            attached = devices()
            if set(attached) - {serial}:
                raise ValueError("Unexpected attached device; refusing ADB recovery")
            # Host command resets offline transports. Only the dedicated CI
            # emulator (or no attached device) may be present here.
            if attached.get(serial) != "device":
                host("reconnect", "offline")
        except TRANSIENT as exc:
            print(f"ADB reconnect request failed: {exc}", file=sys.stderr)
        try:
            host("-s", serial, "wait-for-device", timeout=8)
        except TRANSIENT as exc:
            print(f"ADB wait-for-device failed: {exc}", file=sys.stderr)
        if ready(session):
            print(f"ADB connection recovered; same emulator and kernel boot {session['boot_id']}", flush=True)
            return
        if i < attempts:
            time.sleep(2)
    raise ValueError("ADB transport did not recover within bounded attempts; evidence rejected")


def run_remote(session, command, **kwargs):
    ensure_ready(session)
    try:
        return subprocess.run(["adb", "-s", session["serial"], "shell", "-T", command],
                              check=True, **kwargs)
    except TRANSIENT:
        # The collector controls the stream retry and discards partial output.
        # Recover only the connection here; never append to a failed stream.
        ensure_ready(session)
        raise


def load_session():
    if os.environ.get("GITHUB_ACTIONS") != "true":
        raise ValueError("Native evidence collection is restricted to CI emulators")
    path = Path(os.environ["VELA_NATIVE_SESSION"])
    return validate(json.loads(path.read_text()))


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] != "prepare":
        raise SystemExit("usage: native_adb_session.py prepare SESSION_FILE")
    prepare(sys.argv[2])
