# M04/M05 — interactive review components (10.12.2026)

M04: actual native touch trial on the original layers, internal caña hit corridor, opposite hull rotation, release/cancel centring, no grading or awards. Uses already proposed ±35°/40°/s parameters only as technical review values; no production registration. Added mathematical and real-touch test. The four candidate start/goal poses and release assessment still await practical acceptance; no new pedagogy approved. M05: generalized existing two-choice screen to the six confirmed transitions on both tacks; explicit wrongOpening is mandatory for each supplied review exercise, only original LARGO→CEÑIDA has default. Test fixtures cover all six endpoints with provisional distractors, not new production tasks. Two remaining tasks and final distractors still unspecified. No main, signing, audio, artwork, CI or protection changes. CI pending.

# VE-INTEGRATION-FINAL — M06 common persisted loop (10.12.2026)

CI #39 on fc501dc: SUCCESS, 28/28 Default and Compact, confirmed M04/M05/M06 independent models. M06 now has a native M06Lesson adapter to the common TrainingLesson, GameProgressStore, and existing three artwork layers/shared SailingExerciseField; the field uses the same review animation as the former preview, guards answers until full viewing, no duplicate acceptance, retry/replay without extra award. MissionSet extracts the existing catalogue logic once and enables isolated instrumentation with separate preferences; production still uses MissionRegistry (21 real active tasks), no fake M04/M05 or production M06 route. Added test for locked entry, replay without change, wrong answer, recreate/restore, full win and second win +0, using real M06 and actual store in isolated test catalogue. M06 phase timing and graphical markers are still review candidates; actual voice file and physical/pedagogical acceptance remain open. No changes to approved content, images, signature, main, protection or release gates. CI on new SHA pending.

# VE-INTEGRATION-FINAL — M04/M05/M06 independent components (10.12.2026)

Reconciled original approved M05 six transitions (also checked by existing M05HandoverTest) with later Decision 029 count eight: two additional transitions and remaining exact distractors lack explicit approval in reviewed sources, not seven unknown transitions. M06 four keys/endpoints are confirmed by data/m06_tasks.json; phase timing/markers remain candidates. M04 owner-approved reverse tiller/bow relation; exact gesture evaluation remains open per original spec. Implemented pure hull-local tiller transform and direction, all six confirmed M05 transition geometries with both tacks, reused opening calculation in existing first M05 preview without changing answer or design, M06 TrainingMission with four technical IDs m06.01…04 and injected actual predecessor, common attempt/ledger tests. No activation of incomplete missions, no new artwork/audio, no new game rules. M07 work proceeds separately. CI on this SHA pending; source tests don't establish full gameplay or pedagogical acceptance. Main, signing, protections and release gates unchanged.

# VE-INTEGRATION-FINAL — M05 first exercise, both tacks (10.12.2026)

CI #34 SUCCESS on merged base 495364f; CI #36 build/Lint PASS and Android pending when this work began. Independent M07 implementation in integration/m07, candidate 2ff7090, QA CI #37. M05: reopened M05_CODEX_START.md in lab/m05 at c11348c and exact M06 handover inherited geometry and task data. First authorized review exercise LARGO → CEÑIDA now uses parameterized shared pose data and supports the mirror of the same task (not an extra task or award), both choices 15°/75°, same renderer and unchanged fixed wind. Mirror arrow is still preview-only. Added JVM oracle and real Android review-screen test on both tacks. The existing active registry, progression, old IDs, original assets, M04/M06 rules and audio untouched. Not activated: remaining seven task/distractor variants and final visual/pedagogical acceptance remain open. No new permanent star or release scope change. CI pending.

# VE-INTEGRATION-FINAL — объединённая основа и общая шапка (10.12.2026)

[CI #33](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48551445303), QA SHA `2f5497f3740b2a33d01c756efd037889573c6409`: SUCCESS; Gradle cache restore, online/offline build, lint, source/APK isolation PASS; Default 25/25, Compact 25/25. [PR #7](https://github.com/VasilenkoElinaAdler/Vela/pull/7) merged: `495364fb65c49b0e1d96649588576e51a1434406`, tree identical to tested SHA; integration/m07 and integration/regata fast-forwarded to the same merge commit, no force push. Main/stabilization/signing/protection unchanged. Integration CI #34 started for merge SHA. B01 incompatible and 18 unverified active audio clip IDs remain release blockers; APK upload skipped.

Decision 030: shared MissionHeader/MissionNavigation already used by active M01–M03 and preview M04–M06. No duplicate Escuchar in active TrainingLesson. Existing Canvas bounds matched but the visible horizontal path spans were unequal; ProgressHeader now uses a shared radius and the actual existing shape extrema to align both visible edges. Added independent pixel-level test for 4/6/7/8 task counts, M03 real navigation/voice slot bounds, inactive terminal/error and voice-off checks, no progress changes when listening. Candidate checks pending; HDR04 physical-device playback and future missions remain unverified. M04 exact four task angles/IDs, input sensitivity/speed, evaluation and demonstration still need owner confirmation; M05 remaining seven task variants/distractors not confirmed in current requirements. Do not register incomplete missions. Next: review new CI, proceed with approved independent mission components.

# VE-INTEGRATION-FINAL — техническая передача (10.12.2026)

Владелец явно разрешил объединение проверенных изменений в интеграционных ветках, актуализацию задач #5/#6 и самостоятельную Android-реализацию через GitHub до единого кандидата M01–M07/43. Regata отдельно; main, подписи, защита, публикация без отдельной авторизации неизменны. [PR #7](https://github.com/VasilenkoElinaAdler/Vela/pull/7) открыт из QA в integration/m01-m06; задачи #5/#6 обновлены, параллельную реализацию Codex не запускать.

[CI #32](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48549825305) на d07f1f152be0e9f5bcbc44d00dc6dfaa7311470a завершён failure: cache restore gradle-dependencies-v2-717f05e958de60cab9ad963b64669acb подтверждён, online/offline build и Lint PASS, отсутствие карточного банка в исходниках и APK PASS; Default 24/25 и Compact 24/25, единственный отказ A08_AUD02 — тест по ошибке требовал удалённый legacy.race.wrong. Регрессии учебного движка и REL33-01/02 прошли в обоих профилях. [Отчёт](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48549825305/artifacts/16406903600). B01 incompatible. Исправление ограничено тестом: все пять действующих событий и декодирование всех выбранных файлов проверяются, дополнительно проверяется отсутствие старого события/clip ID. Merge после повторного полного CI PASS, без обхода. Android runtime не изменён.

# Decision 033 — прекращение стабилизации старого альбома (10.12.2026)

По прямому разрешению владельца удалены из нового QA-кандидата старые 30 draft карточек, альбом, независимые модели Round/Race/Knowledge/CardData, старые тесты и генерация карточных assets. История Git сохранена. N13 больше не целевой сценарий; прежний CI #31 относится к удаляемому прототипу. Сохранены учебные правила, постоянные earned IDs, сохранения, общий UI и изображения, подпись, защита, offline и аудио-gate. В `integration/regata` (база `512c116`) отдельная разработка ещё не начата. Реестр сейчас M01–M03/21, M04–M07 ещё не интегрированы. Добавлена точка подключения модуля и проверка полного графа 7/43. Золотой кубок и Regata пока не реализованы. Проверки REL33-01…03 и полный Default/Compact должны пройти на новом SHA. Старые ветки #5/#6 не изменены; без merge. Статус: **реализовано в QA, фактическая приёмка ожидается**.

# VE-QA-STABILIZATION — отдельный QA-кандидат (10.12.2026)

Владелец явно утвердил VE-QA-STABILIZATION: только `qa/vela-stability` от `512c116021f9559feb37d27c4ad2bf71a51a2c17`; изменение CI, диагностические тесты и минимальное исправление подтверждённого N13. Без merge, изменения подписей, защиты, Decision 029/030/032 или рабочих веток #5/#6.

[CI #30](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48543888350) на `dfc889ca6dbb4b321c7adbccaa96356310ff79bf`: online и полный `--offline --rerun-tasks` build/unit/lint PASS; `cache-read-only: false`, сохранён кеш `gradle-dependencies-v2-717f05e958de60cab9ad963b64669acb`. Повторное использование новым запуском ещё не проверено; кеш QA не переносится автоматически в sibling integration. Android Default 27/28, Compact 27/28, единственный отказ N13 (не потеря маршрута: albumNodes=1, homeNodes=0; последняя карточка VELA-030 видима до и отсутствует после recreate, scroll до max, после max-100 в семантических единицах). N13-R02/R04 прошли. B01 incompatible; APK не выдан. [Отчёт](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48543888350/artifacts/16405606627).

Кандидат исправления: сохранять якорь конца LazyColumn только при фактическом достижении конца; для остальных позиций прежний индекс/смещение. N13 проверяет две последовательные recreate без прокрутки, сохранение конца и границ последней карточки. R03 проверяет Back/Volver/Inicio с синтетической открытой карточкой только в instrumentation. Реальные 30 черновиков остаются закрыты, Regata закрыта. Статус: **реализовано, приёмка ожидает полного CI**. Следующее: проверить cache restore, online/offline, Default/Compact, REL29-02 и фактические результаты N13; не сливать без отдельной авторизации.

# Decision 032 — Android-разработка M07 разрешена (10.12.2026)

Владелец утвердил отдельную ветку `integration/m07` для [Issue #6](https://github.com/VasilenkoElinaAdler/Vela/issues/6) и открытие M07 после полного успеха M06. База `066625d94441fa885ff2843185d1886cfcb2fe76` из `integration/m01-m06`; Decision 029 / первый релиз M01–M06 (37/ES) неизменен. Комплект Decision 031 утверждён и не изменён. Код на базе ещё регистрирует M01–M03; реальный переход M06 → M07 заблокирован до появления M06, независимые части разрешены. [CI #28](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48539316323) failure, Unit tests and build; причина не проверена. Push CI не включает новую ветку; workflow_dispatch/локальные проверки по существующим правилам, без изменения gates. Android-реализация, синхронизация, APK и педагогическая приёмка не подтверждены; временный голос не production.

# Decision 031 — M07, комплект передачи утверждён (10.12.2026)

[Архив v1.0.0](../design/Vela_M07_Handover_v1.0.0.zip) — 733662 байта, 30 файлов, SHA-256 `66c24a391ec030b9c3b0bd5911b0f84708bbfda6e44d54bb0099a36d6c7b05b5`; исходные байты сохранены, Git blob `b64afcc4b4bce5214a25a78ca71f4c271a15e03e`. Владелец разрешил загрузку и подготовку задания Codex, без Android-изменений и изменения состава релиза. См. [Decision 031](DECISIONS.md) и контракт VE-M07. Спецификация, каталог, 3 слоя, тестовые аудио, HTML, контрольные рендеры и M07-01…16 в комплекте. Архив содержит исторические отметки «на утверждении»; актуальный статус — утверждён и передан. Android-код, реестр, APK, сборка M07 и педагогическая приёмка не выполнены. Права/произношение временного голоса не подтверждены; production BLOCKED. Прототип проверен Chromium/offline с инъекцией тестового localStorage; не Android-проверка. Исходный HEAD `88a3cf3d783d12ae7428d5ad6241d70e0b33bf7d`; CI #27: failure ([run](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48534513386)). Текущий релиз Decision 029 неизменен: M01–M06 / 37 / ES. M07 остаётся вне #5 и ждёт отдельного разрешения реализации.

# Decision 030 — общая шапка миссий (10.12.2026)

Утверждена владельцем верхняя панель v0.1.2: Inicio / центральный динамик / Misiones, равные боковые кнопки, независимые центрированные сердца/звёзды, без номера миссии и отдельной Escuchar в активном задании. [UI-04](PROJECT_CONTRACT.md), [Decision 030](DECISIONS.md), HDR01–HDR06, дополнение [VE-SHARED-HEADER](VE_RELEASE_M01_M06.md) к #5. На момент фиксации исходный HEAD 077e2dc356a5a75b678bd1338b174d74e39621df; Android-реализация и приёмка не выполнены в рамках этой записи. Новые записи/изображения не создавались; M07 не добавлена в текущий релиз, Decision 029 неизменен.

**Реализация кандидата.** Общая шапка помещает Inicio и Misiones в равные боковые области, а динамик — в фиксированный центральный слот. Прогресс вынесен из прокручиваемого тела. M01–M03 обращаются к существующему AudioController; незаписанные вопросы M04–M06 оставляют кнопку видимой и неактивной. Нативный снимок M04 выявил смещение корпуса относительно руля. Оба слоя теперь совмещаются на оси из handover, и проверка пикселя на Android предотвращает повтор ошибки.

**Регрессия N13.** На `5c061b3` прошли 25 из 26 Android-тестов на API 35 в каждом профиле. Отчёт указал на потерю видимости последней карточки после пересоздания Activity. Альбом теперь сохраняет индекс и смещение элемента через LazyListState. Сценарий по-прежнему проверяет видимость после пересоздания без дополнительной прокрутки. Проверка B01 на исходном CI показала несовместимость debug-сертификатов.

# VELA Integration M01–M06 — 09.12.2026

Владелец 09.12.2026 подтвердил продолжение [утверждённой 07.12 стратегии](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06): один интеграционный Android-кандидат, без обязательных отдельных APK миссий. Цель единого кандидата и первого публичного релиза — **6 миссий / 37 заданий / максимум 37 постоянных звёзд**, ES (7+6+8+4+8+4), по [Decision 029](DECISIONS.md#decision-029--первый-публичный-релиз-m01m06-09122026-утверждено-владельцем). Остальные условия 027 сохранены. Публикация отдельно. Main, stabilization, подпись, защита веток, Play и release workflow не меняются.

## Проверенная исходная точка

- Рабочая ветка `integration/m01-m06`, последний проверенный SHA кода [b5c15646ba05b4765d14687d794fb06a85493d47](https://github.com/VasilenkoElinaAdler/Vela/commit/b5c15646ba05b4765d14687d794fb06a85493d47); [CI №21](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/47932579529) success: unit/build, emulator gameplay journey, test reports. APK upload skipped; имеется android-test-reports, не APK. Документационная актуализация не является новым техническим прогоном.
- M01 TOP (7), M02 SIDE (6), M03 Rumbos (8) — интегрированы; 21 задание / 21 permanent. M03: восемь `courses.*` ID, пара task ID/направление ветра в `training_order_v4_courses`. Ключи и формат TOP/SIDE сохранены.
- [CI №20](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/47931073306): Default 21/21, Compact 15/21, шесть ошибок ввода до прокрутки; в #21 исправлены тестовые действия с прокруткой, обязательный gameplay journey прошёл. CI #18 ранее воспроизвёл проблему POPA из-за вычисления по обрезанным семантическим границам; контур и исходное поле сохранены.
- `stabilization/0.3.6` @ e9c203ea993ef384ee4b3a02070f10090c4ade53, [CI №22](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/48045320550) failure на Android gameplay journey. Не брать эту ветку как базу и не переносить её целиком. Исходная интеграционная точка с архивами — efa4a26121cbce313a6b5e4875adb989b96bb270.
- B01: совместимость сертификата с установленной версией и сохранность данных требуют отдельной фактической проверки; D1 не закрыт. Публикация не разрешена.

## Текущая очередь

Decision 029 утверждает состав релиза, но не закрывает механические параметры M04–M06, аудио/права, B01, D1–D3. Не подменять отсутствие подтверждений предположениями; независимые части продолжать. Android-версия на исходном HEAD: 0.3.7-integration / versionCode 10, release ID com.velaelina.cards, debug .debug, minSdk 24, target/compile 36. Последний CI #21 не выдавал APK. Release Gradle зависит от verifyLicensedAudio; обход запрещён.

1. **M04 — [issue #4](https://github.com/VasilenkoElinaAdler/Vela/issues/4)**, 4 задания. Задача актуализирована для интеграционной ветки. Использовать [новый архив графики M04](https://github.com/VasilenkoElinaAdler/Vela/blob/e9c203ea993ef384ee4b3a02070f10090c4ade53/Vela_M04_Art_Handover_v1.0.0.zip), существующие спецификации и проверенные слои/pivots. Реализовать экран/renderer, не выдумывать окончательные сценарии, жестовые допуски и параметры механики; отсутствующие утверждения вынести в один конкретный запрос владельцу. Не активировать неполную миссию для детей.
2. **M05 — [issue #3](https://github.com/VasilenkoElinaAdler/Vela/issues/3)**, 8 заданий и 8 звёзд. Материалы переданы и проверены 08.12: [Vela_M05_Handover_v1.1.0.zip](https://github.com/VasilenkoElinaAdler/Vela/blob/bc3e0e56f126d3183061dab6ac46c251712f0fbc/Vela_M05_Handover_v1.1.0.zip), SHA256 fc2bacad94cdb46d3433d986ade7d7210fd0162d419283b79fd878699d5580ab; три слоя, geometry.json, первый экран Largo→Ceñida. Учебные heading/opening: 45°/15°, 90°/45°, 135°/75°. Этап A — реальный общий Android-экран. Этап B — остальные семь вариантов после утверждения состава/дистракторов; ES-запись вопроса и права ещё не подтверждены. `lab/m05` сохраняется как источник материалов, отдельный APK не нужен. Если M04 ожидает утверждения, продолжать независимую часть M05.
3. **M06 — Cambios de amura**, 4 задания / 4 звезды. Актуальный комплект для вёрстки: [M06 Android Layout Handover v1.0.0](../design/Vela_M06_Android_Layout_Handover_v1.0.0.zip), 25 293 байта, SHA-256 `02ca62fa7e8655c7f4d23984cc75b844beecabcb766e00740b16a6ab36e4cf6d`; основной документ внутри — `M06_ANDROID_LAYOUT.md`. Использовать тот же экран Bubble Gum и ровно три оригинальных слоя M05 v1.1.0 (1026×1026 RGBA), исходные pivots и общий renderer, без дублирования PNG. Канонический архив M05: [lab/m05](https://github.com/VasilenkoElinaAdler/Vela/blob/c11348cd550c7f20ccdc168a19f9e7f539a910b3/Vela_M05_Handover_v1.1.0.zip). Ключ 06.01/02 PROA, 06.03/04 POPA; конечные раскрытия 15°/75° наследуются от M05. Генератор `prepare_m06.py` извлекает слои после проверки SHA-256/манифестов. Старый [Vela_M06_Handover.zip](../design/Vela_M06_Handover.zip) сохранён как исторический источник педагогики и прототипов, не эталон вёрстки. Локальные CRC 10/10 и внутренние SHA-256 9/9 проверены; отчёт о прежних тестах внутри ZIP относится к математике и синтетическому HTML, не Android. Промежуточная динамика, длительность, маркеры PROA/POPA, окончательные runtime ID, визуальная и педагогическая приёмка, ES-аудио/права остаются открытыми. Android-код данной передачей не изменён.
4. После подключения всех шести — полная техническая и регрессионная приёмка Default/Compact по §10, проверка данных, D1, совместимой подписи и фактического APK. Затем педагогическая приёмка владельцем. Отдельные миссионные APK не являются условием продвижения.

**Промежуточный Android-кандидат от `95eaf40`.** M04 и первое упражнение M05 доступны в инструментальных Android-тестах. M04 использует четыре оригинальных слоя и отдельные оси корпуса и руля. M05 показывает LARGO → CEÑIDA, использует общий reducer и сохраняет предварительную звезду в состоянии тестового экрана. Экран для проверки M06 использует ту же компоновку и три слоя яхты M05. Доступны четыре зеркально связанные конфигурации с ключом PROA, PROA, POPA, POPA и тестовым показом перед выбором. Промежуточные фазы и длительность показа остаются кандидатами, графические маркеры и новое ES-аудио ожидают утверждения. Проверено побайтовое соответствие семи графических ресурсов исходникам и 1 440 геометрических конфигураций M04. В игровом каталоге доступны M01–M03 с 21 стабильным ID. Полная регрессия шести миссий и D1 остаются этапом после подключения утверждённых каталогов. Проверка release-аудио заблокирована отсутствием подтверждённых прав для 19 ID действующего манифеста.

Альбом Decision 029: исходный CI на `95eaf40` обнаружил, что сохранённая история открывала черновые карточки. Отображение теперь учитывает статус карточки в каталоге, включая счётчики и доступ к деталям. Регрессионный сценарий проверяет закрытие всех 30 карточек и сохранность legacy-записей.

## Историческая точка 07.12.2026 (до актуализации)

[Стратегия интеграции](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06) действует в ветке `integration/m01-m06`. Исходная точка с четырьмя архивами — [`efa4a26121cbce313a6b5e4875adb989b96bb270`](https://github.com/VasilenkoElinaAdler/Vela/commit/efa4a26121cbce313a6b5e4875adb989b96bb270). Контрольная точка `stabilization/0.3.6` — `51c1477a64c80cdaac77e8452c5ed03c2e2969e1`.

- В интеграционном кандидате M01 TOP (7), M02 SIDE (6) и M03 Rumbos (8), всего 21 задание и 21 постоянная звезда. M03 использует восемь `courses.*` ID и сохраняет пару из ID задания и направления ветра в `training_order_v4_courses`. Ключи и формат TOP/SIDE сохранены.
- [CI №18](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46960172256) воспроизвёл ошибку проверки POPA. Тест рассчитывал точку по обрезанным семантическим границам поля. Ввод в регрессионном тесте рассчитывается по полному размеру рисунка и переводится в координаты видимой части. Контур POPA и исходное поле сохранены.
- [CI №20](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/47931073306) запустил полный инструментальный набор в обоих профилях. В Default прошли 21 из 21, включая POPA и M03. В Compact прошли 15 из 21. Шесть сценариев выявили ошибки ввода на узком экране, где тесты обращались к элементам до их прокрутки в видимую область. Проверки сохранены. Для следующего прогона тесты прокручивают частично и полностью скрытые элементы перед действием.
- **M04,** `Vela_M04_Final_Specification.md` §§2–4, 9. Требуются четыре утверждённых сценария с ID, исходными и целевыми координатами, правила жеста и допуски, траектория демонстрации без обрезания и принятые визуальные слои. Проверки архива воспроизводят обрезание руля и перекрытие ветра правой целью.
- **M05,** `VELA_M05_SPECIFICATION.md` §§7–8, 11. Макет и шесть переходов подтверждены. Требуются оригинальные раздельные слои с осями, эталонная геометрия правильных и неправильных вариантов для шести переходов на обоих галсах и запись испанского вопроса с подтверждением прав.
- **M06,** `Vela_M06_Specification.md` §§4, 8, 11. Ключ PROA, PROA, POPA, POPA подтверждён. Требуются утверждённые визуалы и фазовая геометрия четырёх манёвров с зеркальными вариантами, оригинальные раздельные слои, окончательные ID и три испанские записи с правами.
- Полная приёмка 35 заданий ожидает M04–M06. B01 требует существующей совместимой подписи и установки поверх предыдущего APK с сохранением данных.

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

# VE-INTEGRATION-FINAL — seven-mission integration candidate (10.12.2026)
Owner explicitly requested connecting M04 and M07. Parent integration/m01-m06 0e2d1f3 registers actual M04/M05/M06, 37 tasks; CI #46 pending. M07 source 37895ae, CI #42 PASS isolated tests. Synchronize source in integration/m07 as an unaccepted candidate (not a verified merge into main or release): add real M07 prerequisite m06, real MainActivity route, six stable IDs and two persisted answers, reconcile shared TrainingLesson scroll and sequence audio. Registry now has 7 missions / 43 IDs. M07JourneyTest checks actual catalogue lock, physical answer taps, restore, +6 and repeat +0; earlier achievements seeded for this focused test, not a full seven-mission journey. CI required before acceptance; actual M07 voice clips, first-entry pulse and correct-word repetition not yet complete; M04 candidate scoring and M05 candidate distractors still require pedagogical validation. Regata module remains absent, button disabled even after qualification. Main, keys, branch protection, release and artwork unchanged.

Concurrent integration/m01-m06 commit 23600ed adds real M04/M05/M06 route regressions and M04 feedback. Preserve all three files in seven-mission candidate, adjust M06 test seed to only earlier missions, and assert real M06 → M07 transition. No tests reported as passed for this merge; QA pending.

## Decision 035 — QA APK

Владелец авторизовал отдельную выдачу семимиссионного QA APK. CI #49 на 3456e97: unit/build (включая Lint и AndroidTest compilation) PASS; offline cache и Android journey ещё не завершены на момент проверки. В QA workflow добавлены исключительно два success-only QA steps: сверка исходного APK SHA после тестов, metadata/предупреждения, отдельный artifact 14 days. Main release artifact step сохранён; нет изменений runtime, подписи, защиты или release gate. Новый CI должен подтвердить полный результат и фактическую загрузку; выдача не подтверждена до наличия артефакта. B01 остаётся независимым блокером in-place update.

Параллельное изменение 54a0ee6: добавлена first-entry voice hint / correct-term feedback в M07, общий AudioController и Android тест AUD035. Сохранено без изменения кода; фактические M07 recordings не добавлены. CI #50 на 54a0ee6 выполняется; проверка функций и прав остаётся открытой. QA delivery основан на этом новом HEAD, а не на устаревшем 3456e97. Предыдущая попытка CAS остановлена из-за изменения HEAD; работа не потеряна.

## CI #51 — targeted visual regression investigation
CI #51 (3567326) failure: online/offline build, unit, lint, APK certificate/checksum PASS, 11,541,018 bytes; previous certificate incompatible (B01 remains blocked). Default 36/37, Compact 37/37; only M07FieldTest.M07_02_sixNativePosesUseFixedMastSheetAndBoomEndpoints: AssertionError Boom endpoint m07.04. Earlier full seven-mission CI #49 on 3456e97 passed. Renderer unchanged by intervening commits; possible screenshot/frame or window-coordinate synchronization issue, not established product defect. Replace global UiAutomation screenshot with synchronized Compose node capture; compute node-local origin/scale matching actual viewport while preserving independent coordinates, color thresholds, pixel radius, all six poses and mast/sheet checks. No change to production code, approved artwork, test criteria, delivery gate, signing or main. Re-run mandatory suite; cause hypothesis remains unconfirmed until results. CI #51 artifact reports 16417658992, no QA APK.

## QA repeated Compact stall — 10.12.2026
CI #50 and #52 attempt 1 both completed 37/37 Default, then stopped making progress after Compact 2/37 until cancellation; #51 Compact 37/37. #52 attempt 2 still running, live log unavailable (404). No confirmed specific failing test; suspect shared emulator state or instrumentation/audio interaction, not proven. Investigate with two fresh separate AVDs in QA only, preserve all checks and conditional B01 fixture, same Compact size/density/font, capture TestRunner start/finish, bounded 8-minute Gradle per profile, collect diagnostics and fail on timeout. Both profiles required for QA artifact; main and other branches retain existing gameplay journey, signing and upload conditions. No production changes. New CI pending.


## Decision 039 rev.2 — quality and localization control
VE-QC-039-01 rev.1: владелец разрешил первый технический уровень в отдельной ветке qa/quality-control-039 от bc614b965b3c6dcf4d5ade0e2a2001fad7b44ccf. Продукт не меняется. Локальный исходный прототип — 32 fixture tests PASS; новый интеграционный вариант проверяется отдельным CI, пока NOT RUN на момент записи. Известные расхождения: старые app_name/title, fixed es в TrainingLesson, M03 TalkBack, отсутствующий утверждённый словарь, неполное аудио и права. B01, административная защита веток и независимое ревью открыты. Никакой выдачи APK/AAB, merge или release.

VE-QC-039-01 cadence correction: CI #60 previous candidate full Android profiles PASS per CI; CI #61 current prior candidate 38/38 fixture tests PASS, online build FAIL due Maven Central HTTP 429, Android skipped; both report artifacts available, no APK issued. Optimized candidate separates ordinary B push/PR checks from full explicit B QA run, avoids duplicate PR run for control candidate. New candidate CI and independent review NOT RUN at commit time. Do not stop independent localization/design work.
