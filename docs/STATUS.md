# VELA Integration M01–M06 — 07.12.2026

[Стратегия интеграции](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06) зафиксирована в ветке `integration/m01-m06`. Контрольная точка `stabilization/0.3.6` закреплена на [`51c1477a64c80cdaac77e8452c5ed03c2e2969e1`](https://github.com/VasilenkoElinaAdler/Vela/commit/51c1477a64c80cdaac77e8452c5ed03c2e2969e1). В рабочей базе доступны две миссии, TOP и SIDE.

- [CI №18](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46960172256) на контрольной точке прошёл валидаторы, JVM, lint и сборку. В Default один из 17 инструментальных тестов упал после касания POPA, засчитанного как ошибка. В Compact прошёл один `AdaptiveNavigationTest`. Последний локальный патч POPA и его тестовый отчёт в проверенной среде недоступны.
- В изолированной копии контрольной точки повторно прошли валидаторы карточек, ресурсов и аудио, 31 JVM-тест и 3 Python-теста. Android Lint завершился с 23 предупреждениями и без ошибок.
- Для M03, M04 и M06 требуются утверждённые спецификации, оригиналы и интеграционные пакеты. Для M05 найдено [задание VE-LAB-M05](https://github.com/VasilenkoElinaAdler/Vela/issues/3), в котором указан недоступный в репозитории `Vela_M05_Diseno.png` и требуются оригинальные раздельные ресурсы и подтверждённая геометрия парусов.
- B01 заблокирован несовместимостью сертификатов №18 и №11. Проверенного APK интеграции пока нет.

# CI #15 / signature findings — Decision 026

Lint and build passed; candidate APK 10,080,892 bytes, but instrumentation did not run (multiline shell script split by runner). Corrected using a single Bash script; no test removed. B01 blocked: #15 and #11 certificate mismatch; four older APKs also have distinct certificates. No key change or destructive reinstall. Full QA pending, no APK release.

# Lint triage — Decision 026

Run #14 report: 31 JVM tests passed, 3 audio Python tests passed; all 27 warnings reviewed. API compatibility correction in run #15; explicit Android 12+ backup/transfer exclusions added to candidate with existing allowBackup=false. See STABILIZATION_0.3.6.md. D1 not yet passed.

# VE-036 — technical verification continuation

Run #14 failed Android Lint NewApi: windowLightNavigationBar in unqualified theme requires API 27, minSdk 24. Audio manifest and source-byte checks passed; JVM and Android-test compilation reached, emulator and certificate gates not run. Candidate fixes resource qualifier, retains existing theme colors/behavior on API 27+, minSdk, keys and rules. New CI pending; no APK delivery.

# Audio extension — Decision 025 (candidate)

Points 35–44 authorized and implemented in stabilization candidate; see [Audio system](AUDIO_SYSTEM.md). Original recordings retained; no paid or network services. Build #13 failed at Android-test compile (DpRect bounds), corrected separately in commit 5300a0184764a67c0095a4fb9d7ee41933c21d95. Audio and stabilization validation pending, not accepted. Main and signing unchanged.

# Candidate status — 2026-12-01 / VE-036

Decision 024 authorizes 34 stabilization points. Candidate branch [stabilization/0.3.6](https://github.com/VasilenkoElinaAdler/Vela/tree/stabilization/0.3.6), version 0.3.6-stabilization-debug, versionCode 9. **Not accepted or merged.** Main remains the verified baseline 0.3.5 / known defect. Independent [red run #12](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46637635523) fails N01/N02 as expected on original runtime, no APK upload. See [handover and QA trace](STABILIZATION_0.3.6.md) for scope, implementation, blockers and next gate. Candidate CI outcome not yet recorded. Signing and protection settings unchanged; no destructive reinstall.

# Status — 2026-11-28

## Current verified baseline

- Application version 0.3.5-parts-preview-debug, versionCode 8; source/assets commit [2c34e9203e72dabc3e7cc5be4d8a51a91b308380](https://github.com/VasilenkoElinaAdler/Vela/tree/2c34e9203e72dabc3e7cc5be4d8a51a91b308380).
- [Build #11](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46161276018) completed successfully; card and asset validation, JVM tests and one Android emulator journey passed. APK size 10,082,622 bytes; artifact ZIP 9,635,017 bytes. R8 off. Artifact ID 15269543099. No new build requested by Decision 023.
- Two missions: TOP 7, SIDE 6, maximum 13 permanent stars. Three hearts per attempt, no repeated permanent awards; approved Tropical Bubble side illustration. Regata disabled; 30 Spanish cards, all draft. No other locale or production release verified.
- Owner's real-device report: after accessing SIDE, no way to choose/replay TOP via Jugar. Code confirms activeMission selection without an accessible mission catalogue. This is a known navigation defect; successful previous CI did not cover it.

## Decision 023 — approved development system

[Protocol](../DEVELOPMENT_PROTOCOL.md), [agent instructions](../AGENTS.md), [contract](PROJECT_CONTRACT.md), [matrix](ACCEPTANCE_MATRIX.csv), [audit](AUDIT_0.3.5.md) now govern development documentation. Audit records 26 findings; matrix records 38 expected scenarios and baseline evidence, not newly executed tests. Current baseline is not compliant with the new full quality gate. Proposed navigation rules (P), deferred features (D), CI/branch policies and signing are not yet authorized for implementation.

## Next gate as recorded on 2026-11-28

Freeze mission expansion. Prepare a scoped navigation correction candidate (proposed 0.3.6), independent regression and acceptance plan, data-preserving update strategy and exact changes for owner approval. Do not implement or build until explicitly authorized. Other audit risks require prioritization and separate decisions. No claim that every issue is reproduced or fixed.

## Historical status (retained for evidence)

# Status — 2026-11-27
Owner-approved plan recorded in commit 465e754. Android source baseline 0.1.0 and project documentation imported in commit 1e6a0c0. GitHub accepted automatic push/manual dispatch Android test workflow in commit fd7aa91.

## Verified
- Repository files read back; Git blob hashes for Spanish deck, MainActivity.kt, Game.kt, GameTest.kt and android.yml match original archive.
- Local card validator: 30 unique draft cards, 5 in each of 6 categories, valid four-option answer keys; 0 approved by coach.
- Local resource XML: 4 files parse.
- Local Kotlin/JVM smoke: 7 game-round assertions passed, covering correct/wrong answers, double-answer lock, last life, last card, next gate and invalid/zero-life input.
- Android toolchain versions checked for compatibility.

## Pending
- The workflow is configured to trigger on push to main; actual run and Android Gradle/JUnit results not visible through current connector (no push-run listing or dispatch action available). Open Actions in GitHub; if no run, use Android test APK > Run workflow > main.
- No successful Android compile or APK artifact confirmed. No AAB, release signing or Play submission.
- Device testing, stable answer IDs, unfinished-round persistence, difficulty filter, translations, final visuals and coach approval are later gates. Prototype rules, exact colors, icon, app ID and minSdk remain provisional.

## First successful cloud build — 2026-11-27
- First run failed at SDK setup (exit 127); workflow corrected in bbeefe7, using explicit SDK path and Ubuntu 24.04.
- Owner's GitHub Actions screenshot confirms Android test APK #2 at commit bbeefe7: success, 2m18s, one artifact. The build job completed in 2m13s. This is UI evidence of successful CI; the connector did not return the run ID.
- Next: download the artifact, verify APK contents, install on an Android device and perform smoke tests. APK bytes and device operation are not independently verified yet. No production AAB or Play upload.
