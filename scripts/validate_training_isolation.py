"""Decision 033: prevent the retired text-card prototype from re-entering the training APK."""
from pathlib import Path
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
src = root / "app/src/main"
assert not (src / "assets/cards/es.json").exists(), "Retired card bank is still present"
code = src / "java/com/velaelina/cards"
for name in ("Game.kt", "Race.kt"):
    assert not (code / name).exists(), f"Retired model still present: {name}"
main = (code / "MainActivity.kt").read_text()
for token in ("readCards", "CardData", "LEGACY_RACE", "album_cards", "decodeSession"):
    assert token not in main, f"Retired dependency: {token}"
if len(sys.argv) > 1:
    with zipfile.ZipFile(sys.argv[1]) as apk:
        assert not any(n.startswith("assets/cards/") for n in apk.namelist()), "Retired cards packaged in APK"
print("Training isolation: PASS")
