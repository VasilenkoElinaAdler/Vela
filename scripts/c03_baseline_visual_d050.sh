#!/usr/bin/env bash
# Final D1 preflight: original B test-only audit on each isolated fresh profile.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
test "$GITHUB_REF" = refs/heads/diagnostic/d050-ci97-baseline-warmup
profile="$1"
out="qa-reports/$profile/baseline-visual"
pkg=com.velaelina.cards.debug
# Only apps on this disposable CI emulator may be removed.
adb uninstall "$pkg.test" || true
adb uninstall "$pkg" || true
bash scripts/d048_baseline_native.sh "$profile"
failed=0
pull_file() {
    local filename="$1"
    if adb exec-out run-as "$pkg" cat "files/$filename" > "$out/$filename.tmp" && test -s "$out/$filename.tmp"; then
        mv "$out/$filename.tmp" "$out/$filename"
    else
        rm -f "$out/$filename.tmp"
        failed=1
    fi
}
for klass in D048BaselineM04Clock D048BaselineM06SingleStage; do
    rc=0
    timeout 240s adb shell am instrument -w -r -e class "com.velaelina.cards.$klass" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$out/$klass.txt" || rc=$?
    if [[ "$rc" != 0 ]] || ! grep -F 'OK (1 test)' "$out/$klass.txt" || grep -E 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED' "$out/$klass.txt"; then
        failed=1
    fi
    if [[ "$klass" == D048BaselineM04Clock ]]; then
        for i in 0 1 2 3 4; do
            for phase in first last-visible interactive; do
                pull_file "baseline-m04-$i-$phase.png"
            done
            pull_file "baseline-m04-$i-trace.csv"
        done
        pull_file baseline-m04-audit.csv
    else
        for filename in baseline-m06-audit.csv baseline-m06-first-question.png baseline-m06-next-question.png; do
            pull_file "$filename"
        done
    fi
done
printf '%s\n' "$GITHUB_RUN_ID" > "$out/baseline-run-id.txt"
printf '%s\n' "$GITHUB_RUN_ATTEMPT" > "$out/baseline-run-attempt.txt"
(cd "$out"; sha256sum *.png *.csv *.txt | grep -v '  SHA256SUMS.txt$' > manifest.tmp; mv manifest.tmp SHA256SUMS.txt)
exit "$failed"
