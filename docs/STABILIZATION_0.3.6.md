# Vela Elina 0.3.6 — стабилизация (VE-036 / Decision 024)

**Дата:** 2026-12-01. **Статус:** кандидат в отдельной ветке `stabilization/0.3.6`; не выпуск, не merge.  
**База:** main `4120f41193b0e22c118399ac813833c74267f7ea`; последняя опубликованная тестовая сборка #11 (0.3.5, 10,082,622 bytes).  
**Авторизация:** владелец явно утвердил пункты 1–34 версии 0.3.6. Не менять ключи подписи и настройки защиты GitHub. Не менять утверждённые изображения, механику, содержание. Новых миссий и функций будущей регаты нет.

## Протокол BMAD, адаптация без установки

Использованы официальные workflow GDS Investigate → Game Architecture → UX → TEA Test Design → Dev Story → Code Review / Test Review; не выдавать ручное применение протоколов за установленную автоматизацию. Базовые правила AGENTS.md и DEVELOPMENT_PROTOCOL.md действуют. Не добавлять BMAD в runtime или менять Kotlin/Compose. Перед продолжением в Codex проверить ветку, HEAD, CI, открытые замечания и необходимость отдельного разрешения на подключение BMAD.

## Evidence-first investigation

Confirmed: в 0.3.5 MainActivity.kt Jugar -> parts; PartsLesson.kt открывает сохранённую активную миссию и вызывает select(SIDE). GameProgressStore.kt разблокирует только по TOP. Старый GameJourneyTest ожидает SIDE после Jugar и поэтому закрепляет дефект.  
Независимые N01/N02 добавлены перед изменением runtime, red commit `0e1309f0c3ba565e2a298296da3384ca6efd798f`. [CI #12](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46637635523) завершён failure: JVM/build прошли, N01 и N02 упали в Android UI, старый journey прошёл; APK upload skipped. Это ожидаемый red, не регрессия в main.

## Согласованный объём и реализация кандидата (ещё не доказательство приёмки)

| Пункты | Реализация / проверка |
| --- | --- |
| 1–3 | AppRoute, MissionGraph, MissionRegistry, явные ID и prerequisites, registry.next; тест синтетического третьего узла. |
| 4–5 | Отдельный permanent ledger и v4 attemptId/order/cursor/revision; проверка revision + предыдущего состояния перед принятием ответа, одна транзакция SharedPreferences. |
| 6–14 | Jugar -> каталог; явно выбрать открытую миссию; Inicio -> HOME, Misiones/Back -> каталог, Back каталога -> HOME; next по реестру; сохранённый route + missionId через rememberSaveable; отдельная прокрутка коллекции. |
| 15–20 | Полный порядок сохраняется, подтверждённый reset только выбранной попытки, обработка прерванного feedback, прежние ID и v2 ключи сохранены. Старый порядок восстанавливается лишь там, где он реально сохранён; иначе известный остаток и выполненные ID используются без выдачи новых наград. Не показывать при повторном входе старый +N как новые звёзды. |
| 21–25 | Общие кнопки MissionNavigation, прежняя VelaPalette/VelaTypography и artwork; адаптивная область с прокруткой при малой высоте/увеличенном шрифте; scoped asset read, локальная ошибка и повтор загрузки без создания попытки; освобождение аудио при выходе/pause/stop; проверка bounds. |
| 26–31 | Red test #12, независимые UI/graph/storage/asset tests, lint, offline emulator, compact device + fontScale 1.3, существующие сценарии адаптированы к новому маршруту. |
| 32–34 | CI сравнивает сертификаты #11 и кандидата, при совместимости пробует in-place install на эмуляторе и проверяет сохранённый fixture. При несовместимости/недоступности не обещать обновление и не удалять приложение. Проверка манифеста, APK SHA256 и размер. Матрица из 38 сценариев остаётся источником критериев; результаты до получения логов помечены pending. Upload APK только main + успешный CI + подтверждённая совместимость подписи. |

## QA trace: тесты кандидата (ожидаемые, не результаты)

| ID | Проверка |
| --- | --- |
| N01,N02 | NavigationRegressionTest (те же тесты, что на red). |
| N03 | NavigationRegressionTest N01 disabled; MissionRegistryTest unknown ID. |
| N04,N06,T06 | AdditionalNavigationTest exitDuringAcceptedFeedback; N02 и GameJourneyTest HOME, partial/result/loss; не все варианты feedback отдельно доказаны. |
| N05,N11,T02,T03 | AdditionalNavigationTest explicitRestartAndBack + nextKeepsExistingSideAttempt; реальный Activity recreation, отмена и подтверждение. |
| N07,N08,N09,T04,T05,T07 | GameJourneyTest + AdditionalNavigationTest; 7/13, replay +0, next resume, проигрыш TOP после двух побед. |
| N10 | MissionAssetTest scoped missing archive; отдельно UI error still to prove. |
| N12 | Storage/route tests prove fresh store and activity recreation, not full process death; separate process test pending. |
| N13 | AdditionalNavigationTest albumRetainsScrollAndHome. |
| T01,G01,G02,G03 | Existing unit/UI tests + AttemptStorageTest duplicates. |
| G04,A05 | Existing coordinate tests + AdaptiveNavigationTest real diagram bounds and touch on both views, normal/compact font scale. |
| A01 | MissionRegistryTest synthetic third / invalid graph. |
| A02,A03 | AttemptStorageTest old prefs fixtures, unknown earned ID, invalid v4 snapshot. |
| A04 | Palette/typography reuse and same-width row bounds; full visual comparison pending. |
| A06 | Accessibility equivalent not specified; pending product decision, no new mechanics. |
| A07 | Manifest permission scan, existing UI journeys with wifi/data disabled; no network introduced. |
| A08 | MissionAssetTest all 14 Ogg decode; physical audibility and complete lifecycle playback evidence pending. |
| A09 | Existing 30 draft Spanish cards unchanged, schema validator; other OS locale/fallback test pending. |
| A10 | GameJourneyTest disabled Regata; no race changes. |
| B01 | Certificate comparison & conditional emulator update; physical user's installed signature not known. BLOCK if not compatible. |
| B02,B03 | Candidate workflow checksum, version, tests and report; red #12 documented; green pending. |
| B04 | Production AAB, policies, store listing, four languages, release sign-off deferred. |

## DoD and handover

No P0 marked closed before actual evidence. Preserve reports, record exact candidate SHA/run and outcome; never claim all 38 tests passed merely because CI is green. Physical sound, full process-death, all feedback states, accessibility and visual comparison are distinct proof gaps. Old debug signing key not changed. No branch protection changes. Main remains 0.3.5 until separately verified merge; do not advise uninstall of old app.  
Next for Codex: read AGENTS.md and DEVELOPMENT_PROTOCOL.md, inspect this branch and actual Actions run, perform independent review and complete outstanding approved verification. No uncontrolled regeneration of files, no new content, no publication. If any gate fails, remain on candidate branch and report. 

## Decision 025 addendum
Approved audio architecture points 35–44 integrated; see AUDIO_SYSTEM.md. Build #13 completed failure: Android-test compile of AdaptiveNavigationTest DpRect width/height, fixed in 5300a0184764a67c0095a4fb9d7ee41933c21d95. Red N01/N02 evidence remains. New candidate CI results pending. No claim of green or merge.

## Technical correction after #14
Run 46643611772: audio source validation passed; Lint blocked at NewApi, 27 warnings. Move only windowLightNavigationBar to values-v27, inherit shared theme. No minSdk or design change. Add full Lint diagnostic logging, without suppressions. Full regression, signing and D1/D2 gates remain pending. Owner authorized technical corrections and APK preparation, not new features or key changes.

## Lint triage (run #14 report)
31 JVM tests, 0 failed/ignored; audio Python 3 tests passed. Lint: NewApi error fixed via qualified theme in 305d1de024b86fd7ab64689de6cacde8976dae8f. All 27 warnings inspected: 4 GradleDependency (pinned compatible dependencies; no upgrade during stabilization), 1 PluralsCandidate (inactive legacy race result text), 17 UnusedResources (preserve historical/future content; no deletion), 4 UseKtx (style suggestions; no functional change), 1 DataExtractionRules (explicitly exclude cloud backup/device transfers for all supported data domains on Android 12+; allowBackup=false retained). The last warning is addressed in the candidate; no suppressions. No progress reset, no signing changes. Remaining advisory warnings are documented, not declared security certification. D1/D2 and full emulator regression still required.

## CI runner and signing findings (#15)
Run 46649019728: compile/JVM/Lint success, APK 10,080,892 bytes, audio package verified. Android emulator booted, but tests did not start: reactivecircus/android-emulator-runner splits script by lines and invoked an isolated multiline if with /usr/bin/sh, yielding unexpected EOF. Move identical test/update sequence to a single Bash script, verify bash -n, retain both mandatory default/compact results; collect both reports even on a failed suite. No skipped acceptance tests converted to pass.
B01: #15 certificate c1f2050a78a511204ad7dc44c8a95423ebe5a92e1ada363187305989872aaa0e differs from #11 certificate 52fce4067ba9d7255908951979014060a4621934e17c20a076f2d3811c5eefd0. Independently inspected previous APK signing blocks: #4 60f87b96e184f42363888acedfbea12ef600a886fba7bf68886aa7daf3960b69; #6 10a3fbfb4c398bd5b18cf3d1ad3c80ccc3d452934a158865fc4b81371a65f18b; #9 7de1532648bf507711c13c6fe56e7436d9590551f21cfe425e42b8e00c99fae7; #11 as above. Existing test builds were not signed with one stable certificate. Prior private key availability unknown. No change of keys, no uninstall, no release upload, no merge. Need separate owner-approved signing strategy or distinct fresh-install testing scope; cannot claim in-place update. Signing gate remains unchanged.
