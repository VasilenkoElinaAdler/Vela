# Quality gate for every test APK

> **Decision 023 — Development System 1.0 (2026-11-28).** Read the [mandatory development protocol](../DEVELOPMENT_PROTOCOL.md), [canonical project contract](PROJECT_CONTRACT.md), [acceptance matrix](ACCEPTANCE_MATRIX.csv), [current status](STATUS.md) and [decision log](DECISIONS.md). Older prototype plans and numbers below are retained for history; the contract's A requirements and explicitly approved decisions govern current behavior. P proposals and D deferred items are not implementation authorization. The later [M01–M06 integration decision](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06) sets the development order for those six missions.

Owner direction: make basic functional/UX regressions a developer responsibility, not a repeated manual burden on the coach.
- Unit tests: stable IDs, initial health, correct/wrong events, all terms can start, all permutations possible in sampled seeds, no duplicate adjacent round order, no extra stars from repeated practice, exhaustion, save/resume model.
- Android emulator: install and launch application, title/art/Jugar/disabled Regata order, centred visible Jugar, real touch on diagram, wrong answer reduces one heart, correct answer advances, all four tasks complete, replay varies order and does not increase stars, return home and recreation preserve training state. Test-only dependencies and cloud emulator, no new runtime library or size overhead intended. 
- APK upload gated on successful unit tests and emulator journey; retain reports on failure. No APK labelled tested until workflow succeeds. 
- Human testing remains needed for quality of original art, real touch ergonomics across devices, sound quality and children's learning/motivation. Future automated scenarios must be added for newly found regressions.
- Before Google Play: add screen-size coverage, accessibility and offline device tests, release AAB/signing and policy verification. For M01–M06, full internal technical acceptance follows integration under the approved strategy.

## Curriculum correction for the original lesson — Decision 018
See [Parts curriculum](PARTS_CURRICULUM.md) for the recovered original catalogue and its independent coverage gate. Validate all required terms and their target and audio accuracy during M01–M06 acceptance.

## Decision 019
Independent catalogue and asset validation, all seven hit targets, randomness, repeated awards, exact reaction thresholds and 1500ms, completion priority, actual emulator reaction views. Compile Android test source before emulator startup; fix previous TouchInjectionScope.size compilation error using centre coordinates. Keep APK upload gated on all checks.

## Decision 020 regression gate
Check 3 initial hearts, provisional stars with zero permanent credit before success, third error clears attempt stars, full success awards exactly seven once, replay starts 3/0, successful replay earns +0, intentional failure after prior success displays zero attempt stars while home shows seven earned. Test persistence after exit/recreation, retry and legacy full vs incomplete migration. Keep all existing tests and APK upload gate.

## Decision 021
Independent validation of both catalogues and 19 assets; side zones and thin-part tolerance, separate task IDs, correct order randomization, six-star completion, thirteen permanent stars, replay, unlock and persistent resume on Android. APK gate unchanged.

## Decision 022
Check final side raster SHA-256, exact target centers, narrow-part tolerance, neighboring sail precedence, normalized coordinate invariance at five widths; Android journey includes side replay failure after earlier wins and restart with 13 permanent stars. Actual device ergonomics remain to be tested. No APK upload until all checks pass.

## VE-036 candidate gate
See STABILIZATION_0.3.6.md and ACCEPTANCE_MATRIX.csv. Red run #12 proves baseline defect. Candidate branch runs validation, lint, unit, independent UI/storage/assets with offline emulator, normal + compact fontScale; checks APK manifest, SHA256, cert vs #11 and conditional in-place installation. No upload on candidate branch; main upload only after successful checks and confirmed certificate compatibility. No key change. All remaining evidence gaps explicitly recorded; passing CI is not proof of full matrix. Do not merge if P0 / signature gate unresolved.

## Audio gate (Decision 025)
See AUDIO_SYSTEM.md / AUD01–AUD08. CI validates original hashes and selected asset staging, replacement isolation, license records, Android decode, independent switches, event routing and final APK content. Real-device listening and lifecycle stop evidence still required where applicable. Unverified rights block release AAB/APK; preview only. No external API or runtime dependency.

## M01–M06 integration gate

The [approved integration strategy](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06) calls for smoke and data compatibility checks during integration, then full regression of all six missions in Default and Compact against the existing matrix and each approved mission specification. Preserve the baseline progress and in-place update gate (B01). Match CI evidence and the candidate APK to the same commit before delivery.


## Decision 039 rev.2 — quality and localization control
Применять QC-01–15 и LG-T01–15 по Decision 039. Для development/version-b и qa/quality-control-039 добавлен первый технический gate с фактическими outcomes и фиксированным тест-планом, JUnit, pre/post APK hash, диагностикой ресурсов/аудио; не заменяет действующие проверки. На кандидате не выдавать APK. Неполные языки, отсутствующие обязательные доказательства и неизвестные права блокируют соответствующий допуск. Отчёт сохранять при ошибке, независимое ревью, реальные устройства и D1–D3 остаются обязательными. Прежние исторические игровые критерии применяются только в части, не заменённой Decision 036–039.

**Cadence clarification (VE-QC-039-01):** ordinary B pushes and future B PRs use fast localization diagnostics and fixtures; full B online/offline and Default/Compact evidence is requested explicitly before acceptance, not after each edit. No artifact issuance by the fast job; failed/missing evidence still blocks D1. Candidate control branch performs full integration trial without upload. No mandatory check removed from the full gate.


## Decision 042 rev.2 — C-only infrastructure
C-specific report-only workflow supplements existing legacy workflow, never issues APK. Use exact CI75 base, explicit QA speech overlay for full C checks, baseline ordinary debug contract for fast tests, preserve original QA/release checks. Mandatory C00-T01…T11 in matrix, frozen previous IDs plus new approved tests. Full Default + Compact (fontScale 1.3), online/offline, lint, same tested APK hash, actual evidence, independent review of exact candidate required separately from technical smoke. QA-only success does not authorize public release. Failure/skip/timeout/missing evidence blocks integration. B01 compare to CI75; in-place update only if compatible, no user data deletion. C00 has no APK distribution authority.

## Decision 050 rev.1 — QA-only N09 candidate
Retain D048/D049 exact candidate D1, frozen baseline checks, all registered tests, storage/migration/lifecycle, lint, online/offline builds, both full Android journeys, immutable CI90 QA audio, independent clean exact-SHA review, same tested APK and rights gates. Expand native matrix from 10 to 12 profiles (624 PNG/JSON captures, 336 primary mission-language-profile combinations), adding actual system fontScale 2.0 at 320×640 and 430×932. Compare 32 deterministic control-size sets with same-size 1.3 captures. Require complete exact evidence; no skipped/timeout acceptance. Owner D050 authorizes QA-only delivery on recovery branch only after successful exact D1/review. Package verified identical APK, certificate, update compatibility, provenance and D1 reports. B01 remains; incompatible installs require dedicated clean device/profile, never uninstall or delete progress. Full 200% visual text enlargement, real device TalkBack/listening and pedagogical acceptance not established by this matrix. No AAB/public release.
