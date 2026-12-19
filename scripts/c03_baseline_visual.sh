#!/usr/bin/env bash
# Final D1: original B test-only audit, on the same isolated profile after C.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
test "$GITHUB_REF" = refs/heads/recovery/version-c-from-b
profile="$1"
out="qa-reports/$profile/baseline-visual"
pkg=com.velaelina.cards.debug
# Only this temporary runner's candidate is removed, after its evidence/hash is saved.
adb uninstall "$pkg.test" || true
adb uninstall "$pkg" || true
bash scripts/d048_baseline_native.sh "$profile"
for klass in D048BaselineM04Clock D048BaselineM06SingleStage; do
    timeout 240s adb shell am instrument -w -r -e class "com.velaelina.cards.$klass" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$klass.txt"
    grep -F 'OK (1 test)' "$out/$klass.txt"
    if grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$out/$klass.txt"; then exit 1; fi
done
for i in 0 1 2 3 4; do
  for phase in first motion interactive; do
    filename="baseline-m04-$i-$phase.png"
    adb exec-out run-as "$pkg" cat "files/$filename" > "$out/$filename"
  done
  filename="baseline-m04-$i-trace.csv"
  adb exec-out run-as "$pkg" cat "files/$filename" > "$out/$filename"
done
for filename in baseline-m04-audit.csv baseline-m06-audit.csv baseline-m06-first-question.png baseline-m06-next-question.png; do
  adb exec-out run-as "$pkg" cat "files/$filename" > "$out/$filename"
done
(cd "$out"; sha256sum *.png *.csv > SHA256SUMS.txt)
