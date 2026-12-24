# Decisions
2026-11-27 — Owner approved the eight decisions in MASTER_PLAN.md. Public Vela repository, cloud build. Keep separate from Meridiano Cero and the sailing simulator.
Provisional: game rule parameters, application ID, minSdk, UI colors and icon, language choices, card wording and diagrams. Do not treat baseline implementation as approval.

2026-11-27 — Decision 009 (approved by owner): continuous application size control is a permanent development and release requirement. Compare equivalent builds, preserve offline functionality, review regressions, and add automated reporting. Numeric budget proposals (5 MB optimized base / 10 MB expanded deck) are not yet approved hard limits. Establish limits from measured builds; no change to the tested game or architecture authorized by this decision alone.

2026-11-27 — Decision 010 (approved by owner): Regata gameplay with turn-based offline virtual opponent, correct-answer advancement, error penalty loop, hearts/stars, trophies, knowledge album (two confirmations across separate races), and earned-star boat cosmetics. Existing 30 draft Spanish cards remain the test deck. Prioritize validating engagement before translations/content expansion. No added game engine, network, ads, purchases or mandatory downloads. Numeric race balance, streak bonuses, trophy criteria, cosmetic prices and final visual assets remain provisional. Preserve prior technical decisions and size gate.

2026-11-27 — Decision 011 (owner approved): preserve the two supplied finished Regata and gulls illustrations as single, static, unaltered raster artwork layers (WebP compression permitted; no redrawing, cropping, separation, or vector substitution). Figma is for editable UI: base colors, panels, hearts, stars, buttons, progress track, small boat markers and finish flag. Compose animates the markers, handles gameplay, sound and persistence. Four boats in the illustration are static; only the two small progress markers move. Supersedes the rejected vector artwork preview under design/regata-vector-preview; do not package it. No change to the 30 cards, collection or agreed gameplay. Do not reopen visual design discussions. Current preview values remain provisional. See docs/REGATA_LAYERS.md.

2026-11-28 — Decision 012 (owner requirement): use a single centrally replaceable UI font family across every current and future screen. Roboto is the existing working Figma family, not a final approved new font choice; Android uses explicit generic sans-serif (normally Roboto) in VelaTypography.kt. All Material 3 text roles inherit that family; sizes and weights may differ. No per-screen font families or text baked into illustrations. Figma central variable typography/font-family. Icons use geometry/assets, not an alternate typeface; standard fallback glyphs may be needed. When choosing a final font, verify licensed offline embedding, language glyph coverage for the four intended languages, weights, layout, readability and APK size. No new gameplay/content introduced by this change.

2026-11-28 — Decision 013 (owner direction): Regata 0.2.0 failed engagement test (too difficult and exam-like even for age 11). Freeze new topics and translations until interactive Partes del barco passes supervised child testing. Keep all 30 cards, Regata, collection and approved images. First topic appears first on home. Reuse supplied PROA reference and separate original illustration field, editable/dynamic UI, offline pronunciation and sounds on correct/incorrect attempts. Replace genuine duplicated card questions only after the lesson scope is approved; no change to cards in this prototype. Prototype choices (not owner-approved final content or game balance): four unambiguous zones (proa, popa, babor, estribor), 10 rounds and 10 hearts based on reference, correct earns one star and moves to next term, wrong costs one heart and retries, blank outside boat ignored, no fullscreen interruption. Other visually ambiguous details deferred pending coach review. First lesson assets separate from Regata. See docs/PARTS_PREVIEW.md.

2026-11-28 — Decision 014 (owner requirement, mandatory): one game, one rules system. All current/future topics and card/regatta activities use the same canonical game rules, progress state, rewards, persistence and progress header; no screen-specific forks, hidden balancing changes or alternative rules without explicit owner approval recorded as an exception. Prior owner decisions recovered from Nov 6: a new game starts with 10 hearts and 0 stars; hearts decrease on errors, stars earned for tasks; star maximum not approved; at zero hearts offer Restart or Exit. No invented limits, levels or displayed counts. Three-heart Regata and ten-task Parts prototypes are not canonical. See docs/GAME_SYSTEM.md for the unified architecture and proposed, not-yet-approved balance/lifecycle rules. Consolidation is a build gate for the first topic, before adding any other topic. Keep existing card deck, collection and approved artwork. This documentation commit does not change runtime code or initiate CI.

2026-11-28 — Decision 015 (owner product direction): training → qualification by stars → timed mixed-material regatta → cups → Captain's Passport, final game completion. Register Passport in docs/REWARDS.md as final reward only; no design/photo/camera implementation now. Ten stars and ten cups are illustrative, not final thresholds. One shared rules system remains mandatory. First lesson test remains the only implementation priority; full regatta redesign, other lessons and rewards UI deferred. See latest addendum in GAME_SYSTEM.md. Documentation only; no build triggered.

2026-11-28 — Decision 016 (first-test implementation, owner requests build and extensibility): use shared GameRules/GameProgress/GameProgressStore, stable task IDs, ProgressHeader and VelaPalette. Test only four distinct Parts targets; no screenshot-derived ten-task/star target, no repeated star credit. Temporary test tuning: 10 initial hearts, one heart per accepted wrong answer, one star per unique mastered task, save health and completed IDs before feedback; resume after exit, repeat mastered content for practice without extra stars, restart after zero hearts. These are test parameters, not final balance. Legacy regata source and collection data retained but race entry temporarily locked to avoid two active conflicting systems; timed regata and final qualification thresholds deferred. Preserve card deck and legacy preferences. Keep shared architecture and document future exceptions; Google Play publication goal, APK is test only. See GAME_SYSTEM.md.

2026-11-28 — Decision 017 (owner feedback on 0.3.1): home order title → existing art → large centred Jugar → disabled Regata · Próximamente → remaining content. No subject-name primary button. All terms must have a chance to start; no fixed PROA; randomized order without repeats within a round; avoid identical consecutive full sequences. No star farming: practice can repeat for learning, no extra star for an already mastered stable task ID. Clarify this on completion. Add automated Android UI journey to CI before APK upload; unit tests cover variation, repeat credit, health; device test covers home geometry, actual touch answers, mistakes, practice, navigation and recreation. Owner tests educational engagement, not routine regression. No new topics, art or competition mode. First test of automation itself may need infrastructure correction; no production claim until CI and child test pass.

2026-11-28 — Decision 018 (owner correction): the first topic is the complete boat-parts lesson, not a four-word subset. Recover the Nov 5 original side-view lesson catalogue: Proa, Popa, Casco, Regala, Mástil, Botavara, Vela mayor, Foque, Orza, Timón, Caña. Preserve Babor and Estribor from the current top-view prototype as additional previously implemented terms, pending final diagram/lesson grouping review. All required terms must be displayed and spoken in a random order. Do not silently drop curriculum items when changing diagrams or limiting development to one topic. The supplied current top-view art does not unambiguously depict all original side-view targets, notably the sails; do not invent invisible or overlapping hit zones. Four-target build is a technical prototype, not a complete first topic. Before accepting the first topic, reconcile original diagrams and catalogue, implement accurate targets/audio, and add coverage tests independent of implementation enumeration. Preserve all existing assets and code. No new topics or arbitrary rewards. Documentation only; no new CI run.

2026-11-28 — Decision 019 (explicit owner authorization: Вносить изменения по всем 14 пунктам): first diagram has exactly seven approved targets: PROA, POPA, BABOR, ESTRIBOR, TIMÓN (cyan stern element, no separate Caña), FOQUE (upper red), VELA MAYOR (lower red). Supersedes Decision 018 curriculum for this diagram only. Keep other terms for future review, no new topics. Existing art unchanged. Two consecutive accepted errors → first supplied gull picture + ¡UPS!; three consecutive correct → second gull image + ¡VIENTO EN POPA!; full lesson completion → third gull image + ¡BRAVO!, with completion taking precedence. 1500 ms automatic return; reset series on opposite answer or reaction, no extra reward/penalty, no taps during reaction. Existing sounds plus three offline pronunciations; current synthetic voice provisional. Keep shared rules, stars once per stable task ID, saved progress, home Jugar and disabled Regata. Independent seven-term/asset validation and Android journey gates. Version 0.3.3; source commit skips CI until required v2 asset ZIP is uploaded. Old APK and source preserved. Discussion-only changes forbidden; explicit Вносить изменения required for future edits.

2026-11-28 — Decision 019 correction to match owner-approved wording: final reaction is ¡MISIÓN CUMPLIDA!, not ¡BRAVO!; only intermediate reactions auto-dismiss at 1500 ms. Final image remains on completion screen with practice/exit controls, without duplicate rewards. No new behavior beyond the approved fourteen points.

2026-11-28 — Decision 020 (owner explicitly approved and authorized implementation): replace ten-heart prototype with three hearts per short mission, one lost per wrong answer. Each fresh attempt/replay starts at three hearts and zero provisional stars. Correct unique tasks earn provisional stars; final successful completion commits the required IDs atomically to permanent achievements, new credit only for previously unearned IDs. Third error ends attempt and clears all provisional stars; permanent stars from earlier wins remain. Home shows permanent achievements, mission header current attempt only, terminal screen shows newly awarded stars (+0 on loss or replay). No paid/wait recovery; retry starts fresh, navigation/relaunch preserves current attempt and previous achievements. Existing images, seven terms, randomization, timing and card collection unchanged. Versioned migration: full old seven-ID set proves past completion, preserve seven stars even if old lives are zero; incomplete legacy progress does not qualify and starts new attempt, original legacy preferences retained. Regression tests include partial failure, successful replay, failed replay after success, reentry/relaunch, reset, migration, no duplicate awards. Version 0.3.4. No other changes authorized.

2026-11-28 — Decision 021 (owner explicitly authorized all eight points and approved visual mockup): add second mission, side view. Exactly FOQUE, VELA MAYOR, CASCO, ORZA, BOTAVARA, MÁSTIL. Keep supplied original artwork/colors, remove only white background (preserve pale rudder and centreboard, battens and sail details); transparent WebP on Bubble Gum purple, never redraw. Independent invisible polygon/rectangle hit map; modest tolerance for mast/boom outside exact visible targets. Six distinct side-specific task IDs, including Foque and Vela mayor, because recognition from another perspective is a distinct exercise. First mission retains seven original IDs/zones and art. Shared PartsMission catalogue, PartsState, GameRules, GameProgressStore, ProgressHeader, audio, ReactionPanel; 3 hearts/0 provisional stars per fresh mission, 6 permanent stars after successful side mission, total 13. Unlocked only after first successful mission, Siguiente misión button on first completion, Jugar resumes active mission. Per-mission saved attempts, global earned ledger; preserve v2 first mission preferences, no duplicate awards. Side mission completion remains last available mission; Regata locked, cards and rewards unchanged. New offline archive contains side art and four pronunciations, reuses all existing sounds. Tests cover six side zones, independent IDs, random order, unlock, transition, resume and thirteen-star total. Version 0.3.5. Source commit skips CI until new archive uploaded. No further features.

2026-11-28 — Decision 022 (owner approved all 11 points and final Tropical Bubble raster): use the last approved side-view artwork only (full 1208x1302, purple background, turquoise mainsail, pink jib, cream hull, orange mast, red boom, pale centreboard). Do not use any generated UI mockups or redraw the accepted raster. Convert to WebP quality 94 without crop/stretch; exact new SHA-256 guarded by CI. Keep first mission and its art, shared interface, typography, rules, reactions, sounds, cards and regatta unchanged. Recalibrate only six invisible side targets against the full approved image; normalized coordinates on 592x638 reference, exact part precedence, small tolerance for narrow mast and boom. Add size-invariance tests and side failure after previous success; keep Android full journey and APK size gate. No new terms, rewards or features. Version remains 0.3.5; awaiting final archive upload. Previous side art superseded.

2026-11-28 — Decision 023 (owner explicitly approved all five points: «Утверждаю систему разработки Vela Elina 1.0 по всем пяти пунктам. Вносить изменения в документацию GitHub. Код приложения пока не изменять.»): adopt Development System 1.0 as mandatory documentation. Publish root DEVELOPMENT_PROTOCOL.md and AGENTS.md; docs/PROJECT_CONTRACT.md (A approved, P proposed, D deferred), docs/ACCEPTANCE_MATRIX.csv (38 scenarios, baseline evidence), docs/AUDIT_0.3.5.md (26 findings). Update index/status/changelog and add precedence notices to prior documentation, retaining history. Freeze new mission expansion until foundational navigation defects are corrected and acceptance gates are met. Explicit authorization is required for every implementation scope. Navigation proposals, implementation, new CI checks, branch settings, signing, UI/assets, new missions, race/rewards and production release are NOT authorized by this decision. Current code, assets, version and workflow unchanged; no new build. Contract P/D statuses preserved. Audit baseline 2c34e9203e72dabc3e7cc5be4d8a51a91b308380 / successful run #11; known navigation defect remains open. Next step: propose a separate scoped navigation correction for approval.

2026-12-01 — Decision 024 (owner explicitly authorized all 34 points of 0.3.6 stabilization; architecture 1–5, navigation 6–14, persistence 15–20, UI/resources 21–25, automated QA/build 26–34). Scope covers NAV-01…10, TRY-01…06 and ARCH-01…06 only as specified, relevant QA checks, and documentation/CI evidence. Existing images, 13 task IDs, hearts/reward rules, cards, disabled race, offline preserved. No new features, signing-key changes, GitHub protection changes or Play publication. Isolated candidate branch stabilization/0.3.6; red independent UI N01/N02 commit 0e1309f0c3ba565e2a298296da3384ca6efd798f, CI #12 failed as expected before runtime change. Candidate implementation and validation tracked in docs/STABILIZATION_0.3.6.md. No merge or verified APK until applicable acceptance gates are met. BMAD workflows applied manually; no installer/module changes.

2026-12-01 — Decision 025 (owner explicitly approved points 35–44; keep current recordings, no paid services): central AudioController, separate audio manifest/source and generated art-only assets, four-language schema with es only active, independent persistent voice/effects switches, event priority/volume and lifecycle stop, source/format/hash/size/license validation, offline. Preserve all original bytes, mechanics and approved art; no new clips, subscriptions, provider SDK, locales, signature or GitHub protection changes. Existing undocumented rights marked unverified and block production. See docs/AUDIO_SYSTEM.md (AUD01–AUD08). Candidate only, acceptance pending.

2026-12-01 — Decision 026: owner authorizes necessary technical fixes and mandatory verification of 0.3.6 for testing; no new functions, design, game rule or signing-key changes. Fix #14 Lint NewApi with API-qualified resource, retain minSdk 24. Full regression and existing gates remain mandatory; no production publication.


2026-12-02 — Decision 027 (approved by owner, public-release scope). TOP 7 tasks, SIDE 6 tasks, Spanish only. EN/RU/FR in later updates. Show all 30 cards locked in the first public release. Keep Regata disabled as “Próximamente”. Cups, passport and additional tasks are future scope. Preserve extensibility through stable mission/task/card/locale identifiers and compatible progress storage. Preserve historical earned records. Verify locked presentation on fresh and legacy data without erasing progress. Audio must be free, commercially redistributable, offline and replaceable by owner recordings without game-logic changes. Alternative recordings require approval. The seven-day target covers development, stabilization, technical acceptance and Play preparation; closed testing and Google review have independent schedules. This decision records scope; acceptance of a build requires evidence.

## VELA — INTEGRATION M01–M06 (07.12.2026)

Владелец явно утвердил интеграцию M01–M06 в одно приложение. [Порядок работ](../DEVELOPMENT_PROTOCOL.md#integration-m01-m06) заменяет для этой задачи заморозку из Decision 023 и требование отдельного Lab APK перед интеграцией из [VE-LAB-M05 #3](https://github.com/VasilenkoElinaAdler/Vela/issues/3). В процессе объединения обязательны минимальные проверки работоспособности и совместимости данных. Полная техническая и регрессионная приёмка всех шести миссий проходит после объединения в Default и Compact. Критерии приёмки, подпись, защита веток, утверждённые механика, педагогика и графика обязательны. Decision 027 продолжает регулировать публичный выпуск. Слияние в `main` и публикация требуют отдельной авторизации.

### 09.12.2026 — актуализация материалов M06 (в пределах утверждённой интеграции)

Владелец: «Утверждаю. Загрузи ZIP M06 в integration/m01-m06, актуализируй документацию GitHub и проверь результат. Android-код пока не изменяй.» Основание: требование повторно использовать количество слоёв и дизайн M05 для M06 с другой педагогической целью. Актуальный источник вёрстки — [M06 Android Layout Handover v1.0.0](../design/Vela_M06_Android_Layout_Handover_v1.0.0.zip); прежний архив сохранён. Разрешение относится к передаче материалов и актуализации документации, не к изменению Android-кода, принятию новых параметров анимации, педагогической/технической приёмке или публикации. Новый номер Decision не назначен; ранее утверждённые правила и Decision 027 сохраняются.

## Decision 029 — первый публичный релиз M01–M06 (09.12.2026, утверждено владельцем)

Владелец: «Утверждаю целевой состав первого публичного релиза: 6 миссий, 37 заданий, испанский язык. Актуализируй Decision и подготовь единое задание Codex на завершение интеграции, тестирование и техническую готовность к Google Play. Публикация только после отдельного разрешения.»

Decision 029 заменяет только ограничение состава первого публичного релиза в Decision 027 (TOP/SIDE → M01–M06: 7+6+8+4+8+4=37 заданий; максимум 37 постоянных учебных звёзд по действующим правилам). Остальные условия Decision 027 сохраняются: только ES активен, четыре языка в архитектуре, 30 карточек закрыты, Regata «Próximamente», кубки/паспорт/дополнительные задания вне релиза, совместимые данные, локальное бесплатное коммерчески распространяемое заменяемое аудио с доказанными правами. Никаких изменений утверждённых механик, дизайна, подписей или защиты. Номер 028 не переиспользован: он фигурирует в утверждённых материалах M03 вне журнала; конфликт прежнего предложения Mission Lab не разрешается этой записью.

Единая реализация и полная техническая приёмка по DEVELOPMENT_PROTOCOL §10/D1–D3. Целевой состав не утверждает оставшиеся параметры отдельных заданий и не означает принятие реализации. Задача Codex: [VE-RELEASE-M01-M06](VE_RELEASE_M01_M06.md). Семь дней — цель технической готовности, не обещание публикации. Независимые сроки тестирования с учениками, Play testing и Google review сохраняются. Main, подпись, защита веток, Play Console, отправка и публикация — без изменений и только с отдельной авторизацией соответствующих действий.

## Decision 030 — единая верхняя панель миссий / озвучивание (10.12.2026, утверждено владельцем)

Владелец: «Давай утвердим такую шапку и внесем изменения в базу проекта, чтобы у нас везде в проекте была такая шапка». Утверждена верхняя панель v0.1.2 по Vela_M07_Screen_v0.1.2.png (936×1680, SHA-256 2545ed7ecc5f8bf9b554640a13cc8a6d415fd80743b4c5ad38d767d012264997; оригинал в материалах чата M07). Утверждение относится к шапке, не к остальной графике/механике M07.

Единый обязательный порядок: слева «← Inicio», строго по центру яркий бирюзовый динамик, справа «Misiones»; боковые кнопки одинаковой ширины; два ряда сердец и звёзд независимо центрированы, одинаковая общая ширина, реальные значения. Номер «MISIÓN NN» не показывается в активном задании; идентификаторы, каталог, название/номер в контексте выбора миссии и результаты сохраняются. Без отдельной кнопки Escuchar в теле задания. Положение динамика не зависит от текста, рисунка, ответов, анимации, прокрутки, состояния звука. Озвучивание через единственный AudioController; нажатие не является ответом; настройки Voz/Efectos и приоритет/остановка сохраняются. Навигация и прогресс неизменны. Главное меню сохраняет Ajustes de sonido; каталог и прочие неигровые маршруты не получают бессмысленные кнопки самоперехода или воспроизведения отсутствующего задания.

Разрешено задание Codex на ограниченное общее изменение в integration/m01-m06 в рамках #5: переиспользовать MissionNavigation и ProgressHeader, M01–M06 и последующие миссии используют один компонент; точные критерии UI-04/HDR01–HDR06 в PROJECT_CONTRACT и ACCEPTANCE_MATRIX, Dev Story в VE_RELEASE_M01_M06. M07 применяет стандарт при отдельной интеграции; Decision 029 (6/37/ES), правила/ID/изображения/записи, ключи, main, stabilization, CI gates и публикация не меняются. Никаких новых художественных макетов, копий интерфейса, платных/сетевых сервисов или самовольных записей. Статус: требование утверждено; Android-реализация и приёмка не подтверждены.

## Decision 031 — M07 Ajuste de la vela: утверждение комплекта передачи (10.12.2026)

Владелец утвердил графику M07 v0.1.2 и временное озвучивание для тестирования, затем явно разрешил: «Утверждаю комплект Vela_M07_Handover_v1.0.0.zip. Загрузи его в GitHub, зарегистрируй решение и подготовь задание Codex, не изменяя Android-код и состав текущего релиза».

Канонический комплект: [Vela_M07_Handover_v1.0.0.zip](../design/Vela_M07_Handover_v1.0.0.zip), 733662 байта, 30 файлов; SHA-256 `66c24a391ec030b9c3b0bd5911b0f84708bbfda6e44d54bb0099a36d6c7b05b5`, Git blob `b64afcc4b4bce5214a25a78ca71f4c271a15e03e`. Сохранён без изменения байтов. Внутри DEV_STORY_M07.md, ACCEPTANCE_M07.csv (M07-01…16), data/tasks.json, три SVG-слоя и geometry.json, оригинальный PNG v0.1.2, HTML Lab v0.1.2, исторический HTML, временные записи/манифест, контрольные рендеры, тесты, отчёты и SHA256SUMS.txt. Исторический статус ожидания разрешения на передачу внутри архива заменён этой записью; сам утверждённый архив не перепаковывать.

Утверждены материалы: 6+, одна крупная лодка, 6 состояний (CAZADA, INTERMEDIA, LASCADA на обоих бортах), выбор одного из трёх слов, без видимых градусов. UI-04 / Decision 030, 3 сердца и 6 звёзд по GAME-01…06. Первое посещение: пульсация центрального динамика, без автозвука. По нажатию — три слова по порядку с подсветкой соответствующей кнопки во время реального воспроизведения; после верного ответа — верный термин, сохраняя общую реакцию. Прослушивание не ответ и не влияет на прогресс. Переиспользовать MissionHeader, общий движок/хранилище/AudioController; без WebView и второго плеера. Углы и ID из data/tasks.json — технические данные комплекта; глобальную уникальность ID и предусловия входа проверить до активации. Записи test_only разрешены для технических тестов, не для production: происхождение, произношение и коммерческие права не подтверждены. AUD07/verifyLicensedAudio не обходить.

**Граница авторизации:** разрешены сохранение материалов и документации в integration/m01-m06 и подготовка отдельного задания Codex. Android-реализация, изменение реестра, активация M07, выбор её prerequisite и включение в любой релиз требуют отдельного разрешения владельца. Decision 029 сохраняется без изменений (M01–M06, 37 задач, ES). Не менять Android-код, ресурсы текущего APK, main/stabilization, ключи, защиту, CI workflow/gates, Google Play. Не добавлять M07 в #5 как обязательный объём текущей интеграции. Не начинать параллельную реализацию до согласования. Статус: комплект утверждён и передан в GitHub; Android и педагогическая приёмка не выполнены.

## Decision 032 — отдельная Android-разработка M07 и условие открытия (10.12.2026)

Владелец: «Разрешаю Android-разработку M07. Вопрос 1 — вариант 1, вопрос 2 — вариант 1. Зарегистрируй решение и актуализируй GitHub Issue №6.» Вариант 1 по первому вопросу: разработка параллельно в отдельной ветке с неизменным первым релизом. Вариант 1 по второму вопросу: M07 открывается после успешного прохождения M06.

Разрешена нативная Android-реализация утверждённого комплекта Decision 031 (Vela_M07_Handover_v1.0.0.zip, байты неизменны) исключительно в `integration/m07`, ответственный Codex, [Issue #6](https://github.com/VasilenkoElinaAdler/Vela/issues/6). Стартовая база `066625d94441fa885ff2843185d1886cfcb2fe76` из `integration/m01-m06`. Документационная фиксация решения в исходной ветке разрешена, но Android-код и текущая интеграция #5 остаются без изменений. Decision 032 отменяет только ожидание разрешения на реализацию/выбор ветки и prerequisite из Decision 031; остальные требования 031 и 030 обязательны. Decision 029 не изменяется: первый публичный релиз — M01–M06 / 37 заданий / ES. M07 не добавлять в активную ветку релиза, не сливать ветки и не публиковать без отдельной авторизации.

Условие открытия M07: существующий MissionGraph, прямой prerequisite — фактический stable mission ID M06, доказательство — весь набор постоянных earned task IDs M06 и её существующие транзитивные prerequisites. Не открывать по числу попыток, предварительным звёздам, частичному прохождению или искусственному флагу. Повторный проигрыш после освоения M06 не блокирует M07. Не менять существующие ID и условия открытия предыдущих миссий. После полного первого успешного прохождения M07 по GAME-02 — 6 новых постоянных звёзд, повтор +0, предыдущие достижения сохранены. 43 задания/максимум 43 постоянных учебных звезды — только ожидаемый итог будущего полного каталога M01–M07, не состав первого релиза.

Исходный HEAD имеет активный реестр M01–M03; M06 ещё не зарегистрирована. Поэтому независимую реализацию renderer, каталога, состояния, аудиоподсказки и тестов M07 начинать сразу, но не регистрировать M07 в рабочем каталоге до доступности реального узла M06 (MissionGraph отклоняет отсутствующую предпосылку). Изолированные тестовые fixture-графы разрешены только как тестовые данные, не заменять ими M06 в продукте и не обходить проверку prerequisites. После готовности общего основания согласовать синхронизацию с актуальной M01–M06; не вмешиваться в #5. На исходной базе CI #28 failure на Unit tests and build, коренная причина не установлена этой задачей. Автоматический push CI не включает integration/m07; использовать существующие локальные проверки и workflow_dispatch, если доступен, не менять workflow/gates/ключи/защиту. При недоступном CI честно отметить BLOCKED/NOT RUN. Временное аудио test-only, release verification не обходить. Статус: разработка утверждена, реализация и приёмка не подтверждены.


## Decision 033 — учебный движок без старых карточек; финальная Regata (10.12.2026)

Владелец явно распорядился удалить 30 черновых текстовых карточек, старый альбом и их независимую игровую логику, если они не используются учебными миссиями: ребёнок от шести лет не должен зависеть от чтения карточек. Учебная часть — единый движок M01–M07, 43 уникальных задания и 43 постоянные звезды. После полного освоения открывается финальная Regata, за успешное прохождение которой предусмотрен один золотой кубок. Regata проектируется отдельно в конце, в зарезервированной `integration/regata`; сейчас только точка подключения и проверка квалификации по всем 43 настоящим earned task IDs, без старого банка, фиктивных миссий или активной гонки. Число, формат и содержание будущих игровых заданий, правила гонки и критерий успеха ещё не утверждены.

Отменены требования Decision 013/027/029 о сохранении старого банка/альбома и прежний объём релиза 6/37; в Decision 032 изменена только принадлежность M07 к целевому релизу, отдельная ветка и prerequisite сохраняются. Ранее утверждённые механики и материалы миссий, Bubble Gum, ES, offline, сохранения, подписи и защита неизменны. Исторические записи прогресса пользователей не удалять и не засчитывать старые звёзды в учебную квалификацию. Код старого прототипа остаётся в истории Git, не в активном кандидате. Реализация очистки — только `qa/vela-stability` без слияния с #5/#6; последующая интеграция требует сверки реального HEAD и согласования. Публичный выпуск — после полного технического и педагогического тестирования; публикация отдельно.


### Авторизация реализации VE-INTEGRATION-FINAL (10.12.2026)
Владелец: «Утверждаю VE-INTEGRATION-FINAL. Разрешаю объединение проверенных изменений в интеграционных ветках GitHub, актуализацию заданий Codex и самостоятельное программирование Android через GitHub до получения единого кандидата с семью миссиями и 43 заданиями. Используй утверждённые материалы, соблюдай BMAD, самостоятельно проводи технические проверки. Regata проектируется отдельно. Main, подписи, защиту и публикацию без отдельного разрешения не менять. Начинай с проверки CI №32 и объединения.» Разрешение заменяет ограничение QA-only предыдущей записи Decision 033 для проверенных интеграционных изменений. Не утверждает недостающую педагогику и не разрешает обход CI или release gates.

## Decision 034 — M07: два ответа вместо трёх (10.12.2026)

Владелец: «У нас должен быть один ответ правильный, а другой неправильный. Нам не нужно три ответа, два из которых неправильных. Поэтому внизу экрана мы размещаем два ответа: один правильный и второй неправильный». Уточнение: только седьмая миссия. После демонстрации двухкнопочного варианта владелец разрешил продолжить программирование. Decision 034 заменяет ровно число/компоновку вариантов ответа и связанную последовательность подсказки в Decision 031/030/HDR06. Три изучаемых положения, шесть исходных ID, графика, три сердца, шесть звёзд, prerequisite и общий максимум 43 не меняются. Технический выбор: пары неправильных ответов из показанного предпросмотра, случайная сторона правильного ответа записывается вместе с порядком попытки (L/R, не новый earned ID), остаётся стабильной на повторе вопроса и при восстановлении. Динамик озвучивает только две показанные кнопки слева направо, подсветка по фактическому старту воспроизведения, отмена на ответ/выход/фон. Существующий один AudioController, без новых записей в production. Оригинальный ZIP сохраняется неизменным как источник графики и истории; при конфликте применить Decision 034. Повтор правильного термина после feedback и first-entry tutorial остаются обязательными требованиями, но в этом коммите ещё не реализованы. Не регистрировать M07 до реальной M06.

## Decision 035 — отдельный QA APK (10.12.2026)

Владелец: «Утверждаю отдельную выдачу QA APK со всеми семью миссиями после успешного CI. Не менять main, подписи, защиту и условия публичного релиза. Приступай.»

Разрешена только выдача внутреннего debug APK из qa/vela-stability после всех обязательных проверок того же SHA (online/offline Gradle, unit, lint, APK/manifest/certificate, Android Default и Compact). Отдельное имя артефакта QA-only и явные ограничения; APK SHA-256 повторно проверяется после Android-тестов; версия, package, сертификат, байты, доступная дельта, отчёт CI. Технический выбор: срок хранения QA артефакта 14 дней; clean test device/profile, не удалять ранее установленное приложение и не обещать совместимое обновление. B01 остаётся незакрытым при несовместимой/неизвестной подписи; B02 проверяется по фактическому артефакту. Педагогическая приёмка, права на аудио, release gate, main, ключи, настройки защиты и Google Play неизменны. QA выдача не означает релиз или допуск к детям без решения владельца.


## Decision 036 — VE-B3-GAMEPLAY, ревизия 2 (11.12.2026)

**Статус: утверждено; реализация не разрешена.** Рабочая ветка `development/version-b`, исходный SHA `99c82d7aff79b85ed920ffc1f353768011f75801`. Контрольная `baseline/version-a` неизменна. Владелец: «Утверждаю решение VE-B3-GAMEPLAY, ревизия 2, предложенный Decision 036, база 99c82d7aff79b85ed920ffc1f353768011f75801. Утверждаю правила и границы разделов 1–9. Разрешаю документальную фиксацию решения в development/version-b. Код пока не изменять.»

### 1. Сердца и звёзды
Для всех семи миссий одна модель: новая попытка 3 сердца и 0 звёзд; принятый неверный ответ −1 сердце, повтор того же задания. Верный ответ с первого раза +1 звезда и +1 сердце до максимума 3. Исправление после ошибки переводит к следующему заданию без звезды и восстановления сердца. При нуле сердец — проигрыш. Дополнительные жизни, ожидание восстановления и платное продолжение отсутствуют. Успех требует выполнения всех заданий.

### 2. Сложность и границы результата
Число заданий M01–M07: 7/6/8/4/8/4/6; всего 43. Возможные звёзды при успешном завершении соответственно 3–7/2–6/3–8/1–4/3–8/1–4/2–6. В A успешное завершение даёт полный набор звёзд. Расчётная вероятность завершения восьмизадачной миссии при условном p=0,8 для каждого ответа, включая повторные: A 67,8%, VE-B3 84,3%. Это модель, не наблюдение за пользователями.

### 3. Результат и доступ
P — предыдущий текущий счёт миссии; S — звёзды новой попытки; R — итоговый счёт. Успех: R=S, включая ухудшение. Проигрыш: R=min(P,S). Изменение общего счёта R−P. Проигрыш не увеличивает счёт и не устанавливает исторический рекорд. Общий счёт — сумма текущих результатов миссий, максимум действующего каталога 43. Ранее открытые миссии не закрываются при потере звёзд; доказательства завершения/исторические достижения сохраняются отдельно. Действующий граф доступа и stable IDs не менять; открытие следующей миссии по успешному завершению сохраняется, а не зависит от уменьшившегося текущего счёта.

### 4. Время и рекорды
Отдельно сохранять текущий счёт, исход последней попытки и лучший успешный результат. При сравнении успешных прохождений приоритет звёзд, затем меньшее активное время; равные звёзды и время — ничья. Измерять/показывать и сравнивать в целых секундах; время показывать только после успеха. Без видимого секундомера во время задания и без ограничения времени. Учитывать размышление, исправление ошибки, необязательную подсказку при доступном ответе; исключать блокирующую демонстрацию/анимацию, фон, меню и диалог подтверждения перезапуска. При технически неизвестном времени сохранять звёзды, не устанавливать скоростной рекорд. Не сравнивать проигранное время как успешное. Контрольная серия успешных попыток: 8/02:10 первый результат; 8/01:45 новый рекорд; 7/01:20 ухудшение; 8/02:00 улучшение, но не рекорд; 8/01:35 новый рекорд.

### 5. Экран результата
Существующие компоненты, изображения, Bubble Gum и навигация. Отображать исход, итоговые звёзды и их изменение, время успешного прохождения, новый исторический рекорд только при фактическом улучшении; Jugar otra vez и уместные Siguiente misión/Misiones, сохранить Inicio. Проигрыш со звёздами не обозначать победой. Убрать сообщения о невозможности заработать новые звёзды при повторном прохождении. Демонстрационные схемы ревизии 2 определяют данные, не утверждают новую геометрию, палитру или графический макет.

### 6. Выход, отказ, перезапуск
Inicio/Misiones/Back сохраняют попытку; Continuar возвращает тот же вопрос, порядок, сердца, звёзды и время. Перезапуск до первого принятого ответа без штрафа; после ответа предупреждение о конкретной потере звёзд, подтверждение фиксирует проигрыш по разделу 3 и новую попытку, отмена не меняет состояние. Технический сбой не считается добровольным отказом. Однократная запись терминального результата, без повторного списания при восстановлении.

### 7. Миграция A
Старые звёзды сохраняются как унаследованный счёт, открытые миссии и история достижений сохраняются, отсутствующее время/безошибочность не выдумываются. Незавершённое задание восстанавливается; попытка A помечается переходной, её успешное завершение может открыть следующую миссию, но не меняет унаследованный счёт и не устанавливает рекорд B. Первая новая попытка — полная VE-B3. Не удалять данные. Совместимость установки/подписи проверяется отдельно (существующий B01).

### 8. Scope / non-scope
GameRules.kt, TrainingMission.kt, GameProgressStore.kt, TrainingLesson.kt, MissionCatalogue.kt, MainActivity.kt; необходимые строковые ресурсы, автоматические тесты и минимальная адаптация android.yml для существующего QA CI ветки B. Окончательный объём проверяется по diff. Не менять изображения, геометрию, содержание и порядок миссий, название приложения, профили, AudioController, аудиозаписи, Regata (неактивна), application ID, ключи подписи, main, A. APK и будущий AAB из одного Android-проекта. Не ослаблять QA/права/защиту.

### 9. Независимые ожидаемые результаты (утверждены, ещё не выполнены)
Идентификаторы ниже с префиксом VE-B3, чтобы не смешивать B01 совместимости подписи из действующей матрицы.
| ID | Проверка | Ожидается |
|---|---|---|
| VE-B3-B01 | Ошибка → исправление | 2 сердца, 0 звёзд |
| VE-B3-B02 | Следующий верный ответ с первого раза | 3 сердца, 1 звезда |
| VE-B3-B03 | Три ошибки подряд от 3 сердец | Проигрыш |
| VE-B3-B04 | P=8, успех S=6 | R=6 |
| VE-B3-B05 | P=8, проигрыш S=3 | R=3 |
| VE-B3-B06 | P=4, проигрыш S=6 | R=4 |
| VE-B3-B07 | Первая попытка проиграна | 0 итоговых звёзд |
| VE-B3-B08 | Быстрее, но меньше звёзд | Не рекорд относительно безошибочного |
| VE-B3-B09 | Повторное открытие результата | Нет повторного списания |
| VE-B3-B10 | Выход после ошибки | Полное восстановление состояния |
| VE-B3-B11 | Отмена перезапуска | Без изменений |
| VE-B3-B12 | Миграция 43 звёзд A | Сохранение данных и доступа |
| VE-B3-B13 | Безошибочное прохождение всех миссий | 43 звезды |
| VE-B3-B14 | Полная Android-регрессия | Default и Compact без ошибок |

Дополнительно обязательны lifecycle, достоверность времени, атомарность записи, аудио, навигация, online/offline build и lint. Независимые ожидаемые результаты не выводить из проверяемого reducer.

### Область замены и допуск
Decision 036 утверждает требования к будущей B, не меняет фактические правила A. При отдельно разрешённой реализации заменить противоречащие положения GAME-01/02/03/06, TRY-02 и зависимые положения повторного прохождения и отображения счёта только в части выше; актуализировать связанные критерии, не отменяя проверок сохранения истории/доступа. Decision 033/034 по содержанию и стабильным ID, Decision 030 по общей шапке, Decision 035 по обязательным QA gates сохраняются. Адаптация CI для B входит в утверждённые границы будущей разработки, не разрешена данным документальным коммитом. Ревизия 1 отозвана; ревизия 2 утверждена настоящей командой владельца после возврата на доработку. Другие обсуждённые изменения и синхронизация общего регламента V4 не входят в данное разрешение.

Исходный CI #54 (48665764568) успешен на базе; это доказательство A, не VE-B3. В B автоматический QA workflow и выдача APK требуют адаптации. Независимый исполнитель ревью пока не подтверждён; локальный интерактивный Android-запуск недоступен. До отдельной авторизации разработки проверить Definition of Ready, включая независимое ревью и исполнимый путь сборки/доставки. Код, тестовые исходники, CI, ресурсы, ключи, настройки, main, baseline/version-a и Google Play в рамках данного решения не изменять. Сборку не запускать. Техническая и педагогическая приёмка не проводились.

---

## Decision 037 — VE-MENU-01: многоязычное обучение и языковой прогресс (редакция 1)

**Дата:** 2026-12-11. **Статус:** утверждено владельцем, требования; разработка не разрешена.
**База анализа и авторизации:** `development/version-b`, `169821997a978838bf863cdcd1ead2dfc1f2ed2e`.
**Команда владельца:** «Утверждаю решение Decision 037 / VE-MENU-01, редакция 1, SHA базы 169821997a978838bf863cdcd1ead2dfc1f2ed2e. Зафиксировать требования в журнале решений. Без изменения кода и запуска сборки.»

### 1. Цель
Многоязычность — самостоятельное образовательное преимущество Elina Sailing Coach: обучение парусной теории, морской терминологии и командам на ES (Español), EN (English), FR (Français), RU (Русский). Связывать термин непосредственно с изображением, объектом или действием, без перевода на родной язык. Использовать существующие миссии и один игровой движок, не четыре отдельных приложения.

### 2. Единая языковая система
- LOC-01: один активный язык обучения.
- LOC-02: ему подчиняются главное меню, каталог, названия, вопросы, команды, варианты ответов, кнопки, навигация, голос, реакции персонажей, результаты, статистика, рекорды, настройки, предупреждения, ошибки, текстовые элементы графики, описания доступности.
- LOC-03: централизованные языковые ресурсы; терминология отделена от игровой логики стабильными ID.
- LOC-04: смешивание языков и автоматическая подстановка отсутствующих переводов из другой локали недопустимы.
- LOC-05: все активные языки работают полностью офлайн.

### 3. Выбор языка
- LOC-06: выбор языка исключительно на главном экране.
- LOC-07: после входа в каталог выбранный язык фиксируется.
- LOC-08: внутри миссии исключить смену языка, просмотр перевода задания/ответа, озвучивание на другом языке и смену языка текущей попытки через настройки телефона.
- LOC-09: для смены языка необходимо вернуться на главный экран.
- LOC-10: начатая попытка сохраняет первоначальный язык до завершения или явного перезапуска на этом же языке.

### 4. Прогресс
- LOC-11: доступность ранее открытых миссий общая для пользователя независимо от языка.
- LOC-12: отдельно по каждому языку сохранять текущий результат каждой миссии, звёзды, лучшее успешное прохождение, активное время, незавершённую попытку, состояние учебного прогресса.
- LOC-13: максимум текущего счёта действующего каталога M01–M07 — 43 звезды на каждом языке; не вводить общую валюту 172 звезды.
- LOC-14: результаты не переносятся автоматически между языками.
- LOC-15: начисление и изменение счёта, потеря сердец и сравнение рекордов по Decision 036 rev 2 применяются независимо к каждому языку.
- LOC-16: снижение счёта не удаляет открытые миссии, достижения и сохранённые рекорды.

### 5. Незавершённые попытки
Выход в HOME сохраняет язык, missionId, порядок заданий, текущий вопрос, сердца, звёзды, ошибки и активное время. При выборе другого языка открывается соответствующая попытка или создаётся новая; при возврате на исходный язык восстанавливается его попытка. Не переносить текущий вопрос, принятый ответ или звезду между языковыми попытками. Смена языка не является сбросом прогресса.

### 6. Меню и UX
Главный экран: заметный выбор языка обучения и индивидуальный прогресс четырёх языков. Каталог: результаты выбранного языка при общей доступности ранее открытых миссий. Результат: звёзды, время и личный рекорд соответствующего языка согласно действующим правилам. Окончательная компоновка, размеры, надписи и графика требуют отдельного согласования UX; единственная дизайн-система Bubble Gum. Иллюстративные схемы в обсуждении не являются утверждённым макетом.

### 7. Архитектура и миграция
Переиспользовать Kotlin/Jetpack Compose, MissionRegistry, GameRules, GameProgressStore, AudioController. Версионировать хранение:
| Данные | Область |
|---|---|
| Открытые миссии и общие достижения | Пользователь |
| Выбранный язык | Настройки приложения |
| Текущий счёт | Пользователь + язык + миссия |
| Личный рекорд | Пользователь + язык + миссия |
| Незавершённая попытка | Пользователь + язык + миссия |
| Тексты и аудио | Язык + стабильный resource ID |

Существующие испанские результаты перенести в ES без потери данных, без фиктивных достижений в других языках. Отсутствующее историческое время не выдумывать. Сохранять ограничения миграции A из Decision 036 rev 2. Поддержать дальнейшее расширение каталога и будущие локальные профили без переписывания языковой системы; сами профили не входят в scope.

### 8. Словарь и голос
Инвентаризация всех испанских надписей и терминов → подготовка EN/FR/RU → педагогическое утверждение терминологии владельцем → подготовка голосовых записей → проверка произношения и коммерческих прав → подключение утверждённых ресурсов. Неполную локаль не активировать. Сохранить AudioController, офлайн, проверки прав и манифест.

### 9. Независимые критерии приёмки (утверждены, ещё не выполнены)
| ID | Проверка | Ожидаемый результат |
|---|---|---|
| L01 | Выбор FR | Все пользовательские тексты на французском |
| L02 | Прослушивание задания FR | Французское произношение |
| L03 | Попытка сменить язык внутри миссии | Смена недоступна |
| L04 | Изменение системного языка Android | Язык начатой миссии сохранён |
| L05 | ES 43/43, первый вход в EN | EN 0/43, ES 43/43 |
| L06 | Повторное прохождение на FR | Изменяется только французский счёт |
| L07 | Возврат на ES | Испанские результаты и рекорды сохранены |
| L08 | Незавершённые попытки ES и FR | Независимое восстановление обеих |
| L09 | Проигрыш на EN | Не изменяются результаты других языков |
| L10 | Открытие новой миссии | Доступность сохраняется при смене языка |
| L11 | Повторное открытие результата | Нет повторного начисления или списания |
| L12 | Перезапуск приложения | Язык и прогресс восстановлены |
| L13 | Миграция существующего прогресса | Данные ES сохранены, остальные языки не заполнены фиктивно |
| L14 | Отсутствующий перевод или аудио | Неполная локаль не допускается к активации |
| L15 | Работа без интернета | Все активные языки доступны |
| L16 | Все миссии на четырёх языках | Корректная механика и терминология |
| L17 | Default и Compact | Нет обрезанных надписей и недоступных кнопок |
| L18 | Выход во время озвучивания | Старый звук остановлен, языки не смешиваются |
| L19 | Проверка изображений | Нет непредусмотренных надписей на другом языке |
| L20 | Полная регрессия Decision 036 | Все действующие игровые правила сохранены |

Тесты независимы от реализации. Добавить проверку полноты языковых ресурсов, параметров строк и соответствия аудио выбранной локали.

### 10. Scope / non-scope
Будущий scope: языковая архитектура, необходимые изменения хранилища, выбор языка, отображение языкового прогресса, локализация и соответствующие тесты. Не входят: изменение содержания/механики миссий, полный редизайн HOME, новые миссии, отдельный словарь как игровой режим, пользовательские профили, изменение условий квалификации Regata, новые кубки, паспорт капитана и международные награды, изменение подписи, application ID, версии A или main.

### 11. BMAD и допуск
Investigate — полный аудит надписей, аудио, графики и хранилища; Game Architecture — единый App Locale, независимые языковые результаты и миграция; UX — согласование выбора языка и прогресса; Test Design — L01–L20; Dev Story — реализация после отдельного разрешения; Code Review — независимая проверка; Test Review — CI, Android, миграция и визуальная регрессия; Handover — версия, SHA, результаты, ограничения и проверенный APK при наличии разрешения. Завершение только после доказанной работы всех активных языков, сохранности данных и обязательных проверок.

### Область замены и открытые вопросы
Decision 037 уточняет ARCH-07, языковую часть CONTENT-01, навигацию выбора локали и область хранения результатов/попыток в ARCH-04 и Decision 036 rev 2 исключительно в указанной части для будущей многоязычной B. Механика Decision 036 rev 2, общий граф доступности, состав каталога и стабильные ID сохраняются. Ограничение ES-only сохраняется до готовности и отдельной авторизации активации остальных локалей. Правила квалификации Regata на разных языках остаются открытым вопросом; существующее правило не менять. Конкретный UX, переводы, записи и их права, аудит реальных экранов и графики, миграция, независимое ревью и исполнимый путь сборки/доставки требуют закрытия до соответствующего допуска. На базе анализа CI #58 failure, #59 in progress; не считать это приёмкой.

Текущая авторизация разрешает исключительно добавление этой записи в DECISIONS.md. Не изменять код, ресурсы, тесты, иные документы, настройки, CI, подпись, A, main или Google Play; сборку не запускать. Техническая и педагогическая приёмка не проводились.

---

## Decision 038 — VE-MENU-01: визуальный эталон HOME Bubble Gum Grid (редакция 1)

**Дата:** 2026-12-11. **Статус:** утверждено владельцем, визуальное решение и документация; разработка не разрешена.
**База авторизации:** `development/version-b`, `28c40c2a7da9784de66a9b51592e4f1d8ea233c3`.
**Команда владельца:** «Утверждаю решение Decision 038 / VE-MENU-01, редакция 1, SHA базы 28c40c2a7da9784de66a9b51592e4f1d8ea233c3. Зафиксировать утверждённый Bubble Gum Grid и комплект визуальной документации в GitHub. Без изменения Android-кода и запуска сборки.»

### Утверждённый вариант
Вариант №1 — Bubble Gum Grid. Канонический визуальный референс: [SVG v1.0.0](../design/Vela_HOME_Grid_v1.0.0/Vela_HOME_Grid_reference.svg). Спецификация и предложенные критерии HOME-V01–V08: [VE_MENU_HOME_HANDOVER.md](../design/Vela_HOME_Grid_v1.0.0/VE_MENU_HOME_HANDOVER.md). Исходный SVG и Markdown перенесены побайтово; контрольные суммы — [SHA256SUMS.txt](../design/Vela_HOME_Grid_v1.0.0/SHA256SUMS.txt). Статус утверждения определяется этой записью, а не историческим статусом черновика внутри сохранённого handover. Исходные PNG и ZIP остаются в комплекте передачи из чата: перенос бинарных файлов в GitHub текущим способом не подтверждён; SVG является источником геометрии, PNG — его производной для просмотра.

- Единственная дизайн-система Bubble Gum; фиксированная сетка 2×2 ES/EN/FR/RU, карточки не перемещаются. Выбранный язык: Mint #00E5F5, тёмный текст и короткий Pink #FF20A6 маркер сверху. Остальные: Purple #3B1268, белые названия, жёлтый #FFFF00 прогресс. У выбранного языка звезда и счёт тёмные. Без тяжёлых рамок, дополнительных капсул, галочек и глянца. Jugar Mint, Regata в референсе locked.
- Единое семейство SansSerif/Roboto, типографические роли согласно SVG: язык 20, прогресс 18, Jugar 24, Regata 16. Координаты и размеры относятся к референсу 360×640; нативная адаптивная реализация Compose, не растровая картинка вместо UI. Общие токены и остальные экраны не менять самовольно.
- Иллюстрация и логотип: место сохранено, финальный оригинал предоставит владелец. Назначение стрелки, размещение существующего title и настроек звука и представление недоступных локалей уточнить до допуска разработки; существующие функции не удалять. Числа 43/43, 21/43, 8/43, 0/43 — демонстрационные; в приложении только фактический языковой прогресс по Decision 037.
- Цель визуального качества ≥9/10 по каждому обсуждённому критерию, кроме индивидуальности до предоставления оригинала. Не считать цель достигнутой без реальной визуальной и пользовательской проверки.

### Границы и проверка
Дополняет только раздел 6 Decision 037 (конкретная композиция HOME); сохраняет LOC-01…16, Decision 036 rev 2, Decision 030 в применимой части, текущую механику, квалификацию Regata, stable IDs, данные и миграции. Не активировать неполные локали. Не распространять редизайн на другие экраны без отдельного согласования.
BMAD: Investigate/UX — утверждён визуальный референс; Test Design — предложены HOME-V01…V08, не результаты тестов; Dev Story — до закрытия DoR и отдельной авторизации. До разработки сверить HEAD, полный HOME и локализацию, права/ресурсы, доступ к CI, APK и независимому ревью. CI #59 success на предшествующем SHA `169821997a978838bf863cdcd1ead2dfc1f2ed2e`; не является проверкой нового дизайна. Реальные Android-экраны, APK и педагогическая/визуальная приёмка не проверены.

Настоящая авторизация разрешает запись Decision 038 и сохранение визуальной документации. Без изменения Android-кода, тестовых исходников, runtime assets, CI, подписи, настроек, baseline/version-a, main, Google Play или запуска сборки. Разработка — отдельным разрешением.


---

## Decision 039 — Quality, Localization & Release Governance (VE-L10N-GOV-01, редакция 2)

**Дата:** 2026-12-11. **Статус:** утверждено владельцем, требования и управление качеством; техническое внедрение не разрешено.
**База авторизации:** `development/version-b`, `8f0c01744b4badb85e3854f52577abb867d5003a`.
**Команда владельца:** «Утверждаю решение Decision 039 / VE-L10N-GOV-01, редакция 2, SHA базы 8f0c01744b4badb85e3854f52577abb867d5003a. Зафиксировать полное решение с требованиями LG и QC-01–QC-15 в журнале решений. Без изменения Android-кода, CI, защиты GitHub и запуска сборки.»

Редакция 2 объединяет требования LG и положения редакции 1 с уточнениями QC. Система Vela Quality & Release Control применяется ко всему Elina Sailing Coach; первое направление внедрения — локализация ES/EN/FR/RU. Расширяет действующую Development System, BMAD и Test Architect, не создаёт параллельного регламента. Редакция 1 отдельно не утверждалась.

### 1. Цель
Один Android-проект и четыре полноценные языковые среды: ES (Español), EN (English), FR (Français), RU (Русский). Локализация — часть образовательной концепции. Минимум текста на экране, полноценная языковая среда в учебном содержании, голосе, реакциях персонажей и доступности. Предотвращать, обнаруживать, диагностировать и устранять дефекты; не допускать продвижение результата с известными блокирующими ошибками или отсутствующими обязательными доказательствами. Абсолютное отсутствие всех возможных ошибок не гарантируется.

### 2. Управление и ответственность
Чат согласования локализации — Localization Control: ведение канонического словаря, контроль требований, подготовка заданий разработчику, проверка GitHub, контроль тестирования языковой среды, регистрация дефектов и подготовка материалов приёмки. Владелец определяет содержание, терминологию, дизайн и педагогику, принимает продукт. Android-разработчик отвечает за техническую реализацию, тестирование и устранение дефектов в авторизованных границах. Независимый проверяющий оценивает фактический результат и изменения проверок; самопроверка разработчика не заменяет независимое ревью. Контроль в чате осуществляется при обращениях владельца и получении результатов, без предположения о фоновом наблюдении за другими чатами.

### 3. Источники требований
Актуальный регламент проекта; утверждённые Decision с учётом их области действия; последние явно согласованные продуктовые решения владельца; утверждённые визуальные и педагогические спецификации; исходный код и артефакты Android как доказательство фактической реализации. Код не отменяет утверждённые требования. При конфликте показать оба источника, определить область конфликта, согласовать нерешённое с владельцем; независимые задачи продолжать. Исторические прототипы не являются текущей спецификацией.

### 4. Каноническая документация
Предусмотреть в `docs/localization/`:
| Документ | Назначение |
|---|---|
| MASTER_DICTIONARY.csv | Словарь ES / EN / FR / RU |
| LOCALIZATION_CONTRACT.md | Правила локализации |
| VOICE_CATALOGUE.csv | Каталог аудиозаписей и прав |
| LOCALIZATION_QA.csv | Критерии и результаты проверок |
| LOCALIZATION_CHANGELOG.md | История изменений |

Запись словаря содержит стабильный идентификатор, испанский оригинал, переводы, назначение, видимость, необходимость голосовой записи, применение в TalkBack, источник, редакцию и статус утверждения. Один канонический словарь; точечные изменения с сохранением ID и истории. Утверждённые записи не переписывать без продуктового основания и согласования. Исторические записи сохранять отдельно, не использовать в пользовательском интерфейсе. Создание комплекта — отдельный разрешённый этап.

### 5. Языковая политика
- LG-01. Испанский — базовый язык канонического словаря.
- LG-02. Все пользовательские тексты и произносимые слова соответствуют активному языку приложения.
- LG-03. Запрещены смешивание языков и автоматическая подстановка отсутствующих переводов из другой локали. Утверждённые названия языков на HOME и неизменяемое название продукта — предусмотренные исключения.
- LG-04. Переключение языка исключительно на HOME по Decision 037.
- LG-05. Все активные языки доступны офлайн без дополнительной загрузки ресурсов.
- LG-06. Внутренние описания, недоступные пользователю визуально или через звук, могут оставаться на испанском языке. Существующие технические идентификаторы не переводятся.
- LG-07. Неполные языковые комплекты не допускаются к активации.

### 6. Звуковая архитектура и доступность
Voz — записанные термины, команды и утверждённые голосовые реакции на активном языке. TalkBack — локализованные описания, состояния и действия. Efectos de sonido — общие невербальные звуки. Эффект, содержащий произнесённое слово, подлежит языковой локализации. Реакции персонажей (BRAVO, UPS, VIENTO EN POPA, MISIÓN CUMPLIDA) соответствуют активному языку при отображении и озвучивании. Собственный голос персонажей, состав записей и условия воспроизведения требуют отдельного согласования. Декоративные изображения, смысл которых уже передан доступной реакцией или подписью, не создают избыточных объявлений TalkBack. Учебные изображения и интерактивные объекты сохраняют необходимую семантику; доступный способ решения задания не раскрывает правильный ответ. Исключить недопустимые конфликты речи приложения, TalkBack и звуковых эффектов; проверять системные языковые настройки и фактическое произношение на Android. Сохранить AudioController, раздельные Voz/Efectos, остановку на выходе и действующую политику аудиоприоритетов. Коммерческие права обязательны; временное аудио только в отдельно разрешённых QA-сборках.

### 7. Защита утверждённого продукта
- LG-08. Не возвращать отменённые названия, формулировки и элементы интерфейса.
- LG-09. Единственное название продукта — Elina Sailing Coach.
- LG-10. HOME по Decision 038; каталог и остальные экраны по своим утверждённым спецификациям.
- LG-11. Сохранить семь миссий, 43 учебных задания, stable IDs и правила Decisions 036–037.
- LG-12. Не менять утверждённую терминологию, графику, механику и педагогическое содержание ради технического упрощения.
- LG-13. Не добавлять лишние видимые надписи для реализации доступности.
- LG-14. Каждое изменение пользовательского текста или аудио прослеживается до утверждённого словаря.

### 8. Контрольные ворота
| Gate | Условие прохождения |
|---|---|
| G0 | Испанский словарь утверждён |
| G1 | Переводы EN / FR / RU утверждены |
| G2 | Голос, TalkBack и права подготовлены для соответствующего типа сборки |
| G3 | Полная спецификация HOME готова |
| G4 | Каталог, пиктограммы и остальные необходимые UX-решения согласованы |
| G5 | Dev Story, scope, тесты и Definition of Ready закрыты |
| G6 | Android-реализация завершена |
| G7 | Независимое ревью и проверка исправлений завершены |
| G8 | D1 — технический APK проверен |
| G9 | D2 — педагогическая приёмка пройдена |
| G10 | D3 — релизный AAB и требования Google Play проверены |

Независимые подготовительные этапы параллельны; промежуточные технические сборки только в авторизованной Dev Story, без статуса D1. Незакрытый обязательный критерий блокирует соответствующий допуск.

### 9. Независимые критерии локализации
Дополнить L01–L20, HOME-V01–V08 и действующие QA gates:
| ID | Ожидаемый результат |
|---|---|
| LG-T01 | Все пользовательские ресурсы соответствуют утверждённому словарю |
| LG-T02 | Отменённые надписи отсутствуют в действующем интерфейсе |
| LG-T03 | Все активные локали имеют полный комплект ресурсов |
| LG-T04 | Голос соответствует языку текущей попытки |
| LG-T05 | Все реакции персонажей локализованы |
| LG-T06 | TalkBack использует корректные локализованные тексты и произношение |
| LG-T07 | Декоративные элементы не создают избыточных объявлений |
| LG-T08 | Озвучивание и доступность не раскрывают правильный ответ |
| LG-T09 | Нет недопустимого наложения речи и эффектов |
| LG-T10 | Все четыре языка работают офлайн, включая установленный из AAB вариант |
| LG-T11 | Все семь миссий проверены на четырёх языках в Default и Compact |
| LG-T12 | Миграция сохраняет прогресс, достижения и открытые миссии |
| LG-T13 | Графические материалы не содержат непредусмотренных языковых надписей |
| LG-T14 | Независимое ревью проверяет фактический diff и соответствие scope |
| LG-T15 | APK, исходники и отчёты CI относятся к одному SHA |

Ожидаемые результаты определять до реализации независимо от проверяемого кода. Автоматические проверки ресурсов не заменяют визуальные, звуковые и accessibility-тесты на Android.

### 10. Управление дефектами и обязательные требования QC
| ID | Требование |
|---|---|
| QC-01 | Замкнутый цикл диагностики и исправления |
| QC-02 | Структурированный отчёт каждого дефекта |
| QC-03 | Регрессионный тест до исправления |
| QC-04 | Семь уровней контроля качества |
| QC-05 | Блокировка при отсутствии доказательств |
| QC-06 | Испытание самих механизмов защиты |
| QC-07 | Независимое ревью изменений и проверок |
| QC-08 | Защита канонических требований |
| QC-09 | Защита веток и контроль Pull Requests |
| QC-10 | Раздельные допуски диагностических, QA и релизных сборок |
| QC-11 | Сохранение доказательств и истории дефектов |
| QC-12 | Запрет ослабления проверок ради успешного CI |
| QC-13 | Продолжение независимых задач при локальном блокере |
| QC-14 | Контроль соответствия артефакта проверенному SHA |
| QC-15 | Отдельная авторизация отправки и публикации |

Prevent → Detect → Diagnose → Reproduce → Fix → Verify → Review → Release Gate. Проверить требования до разработки; обнаружить отклонение автоматическими и ручными тестами; локализовать дефект и подтвердить причину; независимый воспроизводящий тест до исправления; минимально необходимое исправление; повторный тест и регрессия связанных функций; независимое ревью. FAIL возвращает к диагностике, PASS допускает только следующий этап. Не останавливать независимые задачи и не менять продукт вне scope.

Отчёт дефекта: Defect ID, Requirement ID, Severity (P0/P1/P2/P3), Location (файл/компонент/экран/миссия), Environment (язык/устройство/состояние), Expected, Actual, Evidence (логи/скриншоты/результаты), Reproduction, Root cause (подтверждённая причина; гипотезу обозначать отдельно), Regression test, Fix (SHA), Verification. Сохранять историю и доказательства в GitHub Issues и связанных отчётах. При повторном дефекте определить, почему ошибка вернулась, почему тест её пропустил и как предотвратить класс подобных ошибок. Рефакторинг только при доказанной необходимости, в согласованном scope. Закрытие по доказательствам, не по факту сборки.

### 11. Семь уровней контроля и диагностика
| Уровень | Область |
|---|---|
| Q01 Requirements | Решения, scope, словарь |
| Q02 Resources | Переводы, аудио, изображения, отсутствие отменённых надписей |
| Q03 Architecture | Один движок, стабильные ID, языковое состояние, отсутствие нежелательных зависимостей |
| Q04 Game Logic | Сердца, звёзды, ошибки, завершение миссий, рекорды |
| Q05 Data | Сохранение прогресса, миграция, восстановление |
| Q06 Android UI | Навигация, касания, размеры экрана, реакции, семантика доступности |
| Q07 Build & Release | Комплектность APK/AAB, подпись, права, безопасность |

Проверять фактический выбор языковой записи. Произношение, эмоциональность, реальное звучание TalkBack, визуалы и педагогика — отдельная проверка человеком. Диагностика указывает нарушенное требование, место, ожидаемое/фактическое и доказательства для воспроизведения, а не только Test failed.

Статусы: PASS — успешно выполнено; FAIL — дефект; BLOCKED — недоступен необходимый ресурс/доступ; NOT RUN — не выполнено; TIMEOUT — не завершено; SKIPPED — пропущено; NOT APPLICABLE — обоснованно неприменимо в согласованном scope. Для обязательного критерия только PASS допускает продвижение; N/A не подменяет обязательный тест. Итоговый gate самостоятельно проверяет факт выполнения всех обязательных проверок, не только общий зелёный статус CI. Не ослаблять проверки.

### 12. Испытания механизмов защиты
В изолированных тестовых сценариях, не в baseline/version-a, проверить намеренные нарушения:
| Сценарий | Контроль |
|---|---|
| Возврат отменённого названия | Q01/Q02 |
| Удаление обязательного французского перевода | Q02 |
| Испанская запись в английском задании | Q02/Q06 |
| Нарушение начисления звёзд | Q04 |
| Повреждение миграции | Q05 |
| Пропуск обязательного Android-теста | Q06/Q07 |
| Подмена проверенного APK другой сборкой | Q07 |
| Отключение обязательной проверки CI | Release Gate |

Защита должна обнаружить нарушение, дать полезную диагностику, блокировать соответствующий допуск; после восстановления корректного состояния повторная проверка должна пройти. Это критерии будущих испытаний, не результаты выполненных тестов.

### 13. Закрепление и защита системы
Переиспользовать действующую инфраструктуру:
| Место | Функция |
|---|---|
| AGENTS.md | Обязательная точка входа; ссылки на регламент и канонические требования |
| DEVELOPMENT_PROTOCOL.md | Порядок разработки, диагностики и исправления |
| docs/DECISIONS.md | Журнал утверждённых решений |
| docs/PROJECT_CONTRACT.md | Обязательные требования продукта |
| docs/ACCEPTANCE_MATRIX.csv | Критерии, тесты, доказательства |
| docs/QA_GATE.md | Условия допуска |
| docs/STATUS.md | Актуальное состояние |
| docs/localization/ | Канонический языковой комплект |
| scripts/ | Диагностические и проверочные программы |
| .github/workflows/android.yml | Автоматическое выполнение обязательных проверок |
| GitHub Issues | Дефекты и сопровождение |
| GitHub Rulesets / branch protection | Защита веток и обязательные проверки |

Localization Quality Gate — обязательная часть существующих проверок: полнота активных локалей, соответствие утверждённому словарю, отсутствие отменённых надписей, корректная маршрутизация голоса, реакции и TalkBack, сохранения и игровые правила, отсутствие пропусков. Защищать канонический словарь и сами проверки от несанкционированных изменений. Предусмотреть защиту контрольной A, запрет прямых изменений защищённых веток, обязательные PR, успешные обязательные CI checks и независимое ревью перед слиянием. Проверить реализуемость с учётом полномочий, тарифа и фактических настроек GitHub; невозможность защиты явно считать незакрытым вопросом, не заявлять её действующей. Любые изменения защиты, CI и программных проверок — только в отдельно согласованном техническом scope. На момент анализа все три ветки A/B/main reported protected=false, rulesets=[]; техническая защита не подтверждена.

### 14. BMAD, доказательства и приёмка
Investigate → Game Architecture → UX → Test Design → Dev Story → Code Review → Test Review → Handover. При дефекте возвращаться к нужному этапу. Отчёт: работа, редакция требований, SHA, доказательства, дефекты/ограничения, состояние gates и следующий разрешённый шаг. Различать прямую проверку, отчёт CI и непроверенное. Не имитировать независимых агентов или тесты. Localization Control сверяет доказательства при обращениях; GitHub хранит требования, код, дефекты и результаты.

Диагностическая сборка — в разрешённом scope, только для разработки/воспроизведения; проверенный QA APK — обязательные технические тесты, независимое ревью, D1, временное аудио только по отдельному разрешению; Production AAB — из того же Android-проекта, D1/D2/D3, подтверждённые права, подпись, полная готовность. Не ослаблять аудиоправа, безопасность, миграцию и сохранность данных. Отправка AAB и публичная публикация — раздельные разрешения. D1, D2, D3 по действующему регламенту; результаты и проверенный артефакт связаны с тем же SHA.

### 15. Порядок внедрения и границы авторизации
1. Зафиксировать утверждённый Decision 039 rev.2.
2. По отдельному разрешению синхронизировать действующие регламенты.
3. Подготовить диагностические проверки и тесты защиты в согласованном scope.
4. Проверить возможности защиты GitHub.
5. Провести испытания намеренными нарушениями.
6. Независимо проверить и принять систему контроля.
7. Использовать при внедрении ES/EN/FR/RU. Подготовка словаря и дизайна продолжается параллельно.

Decision 039 дополняет Decision 037 организацией контроля локализации и критериями качества, а действующую Development System — требованиями QC-01–QC-15 для всего проекта. Decision 025, 030, 033–038 сохраняются в применимой части; не заменять игровые, визуальные, языковые, аудио и release-требования за пределами указанных уточнений. Новые переводы, собственные голосовые записи, механика, графика, дизайн отдельных экранов, правила Regata и состав публичного релиза настоящим решением не утверждаются. Существующие стабильные ID, сохранения, один движок, Bubble Gum, офлайн, application ID, ключи подписи сохраняются. baseline/version-a и main не изменяются.

**Только документальная фиксация:** разрешена запись полного Decision 039 rev.2 в `docs/DECISIONS.md`. Создание канонического комплекта документов, синхронизация других регламентов, Android-разработка, изменение ресурсов, скриптов, CI, защиты GitHub, запуск сборки APK/AAB, отправка и публикация — только по соответствующим отдельным разрешениям. Не запускать сборку по этому решению.

**Доказательства и ограничения на базе:** CI #59 success на SHA `169821997a978838bf863cdcd1ead2dfc1f2ed2e`, не доказательство новой системы. Защита веток не включена по доступным данным. Доступность независимого проверяющего и возможности защиты GitHub не закрыты. Система спроектирована, не внедрена и не испытана; LG-T01–LG-T15, QC и negative tests не считать пройденными. D1/D2/D3 не закрыты.


## Decision 040 — Master Dictionary ES/EN/FR/RU, M06 и завершение голосового этапа (VE-L10N-DICT-01, редакция 1)
**Команда владельца:** «Утверждаю решение Decision 040 / VE-L10N-DICT-01, редакция 1, SHA базы bc614b965b3c6dcf4d5ade0e2a2001fad7b44ccf. Утверждаю предложенный Master Dictionary, новые ответы M06, запрет автоматических переносов и подключение голосовых записей в конце разработки. Зафиксировать решение в журнале. Подготовить единое задание на Android-локализацию. Android-код пока не изменять.»

Статус: утверждено (требования и тексты), не передано в Android-разработку. Источник истины — [MASTER_DICTIONARY.csv](localization/MASTER_DICTIONARY.csv), все 96 строк редакции 1 с четырьмя утверждёнными значениями, включая ранее отмеченные †; номера 39/40 зарезервированы как исключённые варианты ответа M06. Не переписывать тексты без точечного согласования. Номера словаря не заменяют stable task IDs. Поля resource_id, visibility, talkback, voice_id и runtime_use — техническое сопоставление утверждённого комплекта и предложенные назначения для Dev Story; не доказательство наличия ресурсов, записи или прав. Строка 68 — справочный пример, 98 — реальный шаблон; согласование числительных, явная разбивка длинных сообщений, корректное назначение ресурсов/aliases и проверка полноты входят в разработку, не основание молча менять утверждённые слова. Автонимы и название продукта не переводятся. M01/M02 одинаковые названия, отличие пиктограммами и доступным описанием.

### D040-01 — M06
Название: Virada y trasluchada; вопрос ¿Trasluchada o virada?; варианты TRASLUCHADA / VIRADA (строки 36,41,42). Остальные языки — точные соответствия CSV. Ответы определяют сам манёвр, а не пересёкшую ветер часть лодки. В M06 убрать прежний вопрос о proa/popa, не использовать их как варианты, исключить избыточную подсказку выбора рисунка; M05 и M01 сохраняются. M06 06.01 и 06.02 — virada, 06.03 и 06.04 — trasluchada. Сохранить stable task IDs, 4 задания, смысл WindCrossing, анимацию/графику, правила Decision 036 и результат; не переименовывать идентификаторы сохранений.

### D040-02 — защита текста
Все четыре языка, все экраны, пользовательские тексты: запрещены автоматический перенос, разрыв слов/букв, обрезка, ellipsis и подмена текста; равные кнопки имеют одинаковые размеры и размер шрифта. При недостатке места адаптировать компоновку и размеры в пределах читаемости, не запрещать увеличенный fontScale. Допустимы только заранее спроектированные многострочные сообщения/команды. Обязательные реальные Android UI проверки Default, Compact и увеличенный системный шрифт, измерения и скриншоты, включая длинные французские/русские названия. Не считать эскиз доказательством вместимости. При конфликте с ранее утверждённой геометрией не менять её произвольно.

### D040-03 — голос в конце разработки
Уточняет последовательность G2/G5/G6 Decision 039 и G1…G8: готовые голосовые файлы и подтверждение их коммерческих прав не являются предварительным условием разработки текстовой Android-локализации. Сохранить в первом пакете архитектуру AudioController, locale routing, необходимые ID/способ последующего подключения и доступность; записи и их фактическое подключение — отдельно в конце, до финального D1/педагогической приёмки/публичной активации. Утверждённый минимум запланированных голосовых строк: 15–25, 27–30, 31–32, 33–34, 36,41–42,44–46,55–58. Новые технические voice IDs и порядок воспроизведения уточнить в финальном scope; не выдавать план за готовый Voice Catalogue/лицензию. Без временной речи на неподходящем языке, без fallback и без выдуманных файлов/прав; неполные локали не активировать для публичного использования, UI проверять изолированно в dev/test. Остальные требования LG-01…14, LOC-01…16, Decision 025, 030, 033–039, D1/D2/D3 и лицензии сохраняются. D040 не разрешает сборку или выдачу APK/AAB, публикацию, новый аудиоконтент, изменение защиты GitHub и Android-кода.

### Dev Story
[VE-ANDROID-L10N-01 rev.1](localization/VE_ANDROID_L10N_01.md) — единое задание с архитектурой, scope, non-scope, тестами и открытыми вопросами; подготовлено, не авторизовано. Незавершённые части HOME/каталога (иллюстрация/настройки/стрелка/пиктограммы) не выдумывать. Независимый P1 PR #9 по вспомогательному CI остаётся открытым, не блокирует подготовку локализации. Документальный коммит, без изменения Android/CI/защиты; не выдавать результаты будущих тестов за выполненные.

## Decision 041 — временное озвучивание QA и студийная замена (редакция 1, 2026-12-12)
Статус: утверждено владельцем, документальная фиксация. Уточнение D040-03 и прежнего запрета временной генерации в VE-ANDROID-L10N-01 rev.1: финальные собственные студийные записи подключаются в самом конце разработки, но не являются условием выдачи внутреннего тестового APK. Владелец 12.12.2026 прямо указал: «Финальное озвучивание. Все аудио будут заменены на записанные нами в студии. Но это не значит, что эти аудио сейчас нам не нужны. Поэтому аудио мы вставляем генерированные, как и раньше.» После подтверждения расчёта 116 позиций: «Зафиксируй и продолжи работу. У нас уже тестировщики ждут АПК, сидят с утра в офисе.»

Проверенные базы: B `7aacf3cc66249b2c7e530e52af8e5274daa23ca8`; локализация `ee2e82b034b1f298339de805224471a3165ecb92` (CI #70 success, Default 55/55, Compact 55/55, 0 skipped/failed, независимое ревью завершено без замечаний); QC PR #9 `4b2532f18f7c2fce9fce965af8aac3d7ccdb2568` (ревью без открытых замечаний, CI #66/67 не PASS). A и main неизменны. Источник текстов: MASTER_DICTIONARY.csv, Decision 040, 29 обязательных голосовых позиций × ES/EN/FR/RU = 116. Манифест содержит 15 ES voice IDs и 3 общих эффекта; требуется заполнить 101 позицию, сохранив 15 существующих при подтверждении соответствия словарю. Число позиций не утверждает содержимое/произношение/права файлов. Все 116 позиций впоследствии заменить собственными студийными записями; финальные эффекты также с подтверждёнными правами.

Внутренний QA APK: все четыре языка с временными локальными OGG, без сети, без cross-language fallback, сохранение AudioController, manifest, независимых настроек Voice/Effects, остановки звука, stable IDs, механики, утверждённых текстов и графики. Временный звук не production; фиксировать источник, инструмент, хеш и статус прав каждого файла, проверить применимость для закрытого QA; не объявлять права verified без доказательств. Не ослаблять release Gradle verifyLicensedAudio, проверку прав, запрет публичного включения неполных локалей, подписи, application ID, main/A и защиты. При B01 только чистое выделенное устройство/профиль, не удалять A или данные. Разрешение на разработку и создание QA APK — отдельная команда с ID, ревизией и точными базами. AAB/Play/publication вне scope; D1/D2/D3 финального продукта не считать закрытыми.

[Dev Story VE-QA-B-041 rev.1](localization/VE_QA_B_041.md) — минимальный путь к тестовому APK. Эта запись утверждает требования, не разрешает код/CI/выдачу APK автоматически.


## Decision 042 rev.2 — Version C Development & Release System (2026-12-12)
Status: approved by owner; VE-C-00 rev.1 authorized for implementation. Exact owner command: «Утверждаю решение Decision 042 / VE-C-BASE-042, редакция 2, SHA базы 9147d0a662ac00e6d6b94d7843d54d625fbcd66d. Разрешаю разработку VE-C-00, редакция 1, SHA базы 9147d0a662ac00e6d6b94d7843d54d625fbcd66d. Выполнить полный согласованный scope C-00, включая документацию, ветки, Issues, CI, тесты инфраструктуры, независимое ревью и интеграцию. Без изменения Android-продукта, A/B/main/QA75, подписей, защиты GitHub, выдачи APK/AAB и публикации.»
Fix B at tested CI75 SHA; create baseline/version-b, development/version-c, feature/c00-foundation. Central C CONTROL, Issues #12–17, separate chat/branch per package, PR + independent review + test evidence + centralized Handover, registry [VERSION_C_CONTROL.md](VERSION_C_CONTROL.md). C00 only docs/CI/test tooling; preserve Android, A/B/main/QA75, signing, ID, data, existing checks, release gates, protections. No permission for C01–C05 code, APK/AAB or publication. B-001…011 registered as issues, design/physics changes and conflicts with Decision 030 need scoped approval. C-00 acceptance requires C00-T01…11 and independent review. Previous Decisions remain in force; this supersedes only development branch/work coordination. QA and final release gates separate.

## Decision 043 — VE-C-PROT-01 rev.1 (13.12.2026)
Approved protection architecture, exact owner command and subsequent administrative authorization in [Issue #12](https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7671534743) and [implementation preflight](https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7671697891). Freeze A/B/historical B/QA75/main; C requires PR, independent review, unique mandatory admission, strict current base and merge commits; no bypass. Administrative implementation BLOCKED; rulesets not claimed active. Do not activate C before proving eligible formal reviewer and admission. No product or signing change.

### VE-C-00 scope rev.2 — authorization under D042 rev.2
Owner: «Разрешаю разработку VE-C-00, редакция scope 2, Decision 042 rev.2, с учётом Decision 043, SHA базы 9147d0a662ac00e6d6b94d7843d54d625fbcd66d, исходный кандидат 2c89efd61c0b58e5faa64f49a990e38f54022653. Заверши техническую инфраструктуру CI, регистрации пакетов, обязательных тестов, независимого ревью, резервирования и отката. При выполнении критериев интегрируй C-00. Используй последние пять Development Handover и последующие утверждения для подготовки индивидуальных допусков к Android-разработке. Не повторяй проектирование. Без изменения Android-продукта, контрольных версий, подписей, выдачи APK/AAB или публикации.»
Exact added paths: .github/workflows/version-c-admission.yml, scripts/version_c_recovery.py; existing C00 allowlist otherwise. Preserve D039 baseline plan, D041 QA overlay and release block. Full report-only CI on candidate push, PR admission verifies latest actual full report and current review. No functional authorizations. Recovery backup/restore and source inverse proof in disposable checkout. Future package rollback rehearsal must also test retained behavior/data; no actual product revert authorized. Formal protection administration separately tracked D043. Any changed audio/localization inventory requires separately registered approved adaptation, not weakening the old gate.

### VE-C-00 scope rev.5 — authorized integration correction under D042 rev.2 / D043
Owner authorization (13.12.2026): «Разрешаю интеграционную разработку и полный CI VE-C-00, scope rev.5, Decision 042 rev.2 с обязательным соблюдением Decision 043, SHA базы 9d4909a821a674d0a8bc923214df11ec8c2c61a1, источник проверенного исправления 6dffe7301bef74ea196dbacb4070acb0b65ed87a, строго по allowlist и критериям Issue №12, комментарий 7673525451. Создать отдельную ветку fix/c00-frame-sync-r5 и новый PR, перенести четыре точных тестовых файла, добавить одноразовый маршрут и шесть обязательных FRAME-тестов, провести полный CI, независимое ревью и admission. Merge разрешён только при выполнении всех обязательных условий D042/D043, без обхода; при блокере остановиться до merge и предоставить конкретное действие. После merge проверить точный новый HEAD, полный CI, интеграционное ревью, архивирование и откат исходников. PR №19 не объединять. Без изменения Android-продукта, контрольных версий, подписей, ослабления проверок, APK/AAB/Play или выдачи функциональных разрешений.»
Approved exact allowlist and test criteria: https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7673525451. Specialist verified handover: https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7673422373. No change to D043 or release restrictions. No diagnostic PR merge.


## Decision 046 rev.2 — execution of C01–C05 (14.12.2026)
Owner command as recorded in [Issue #12 comment 7694948019](https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7694948019): «Утверждаю Decision 046 rev.2 и разрешаю разработку C01 rev5, C02 scope2, C03 rev1, C04 rev1, C05 rev4 с утверждёнными дополнениями Issues 13–17, база 9ee08862360e2eb649983019a5499c1089139715. Разрешаю параллельную подготовку кода и тестов, последовательную интеграцию после обязательных проверок и создание единого QA APK после прохождения D1. Сохранить данные, подпись, контрольные версии и независимое ревью.»
Preserve D042/D044/D045, exact separate registrations and independent checks. C00 technical acceptance is not D1. No AAB/Play authority.

### C00 rev.5 technical acceptance and VE-C-AUDIO-01 rev.2 execution — 16.12.2026
Owner command recorded in [Issue #12 comment 7754472795](https://github.com/VasilenkoElinaAdler/Vela/issues/12#issuecomment-7754472795): «Принимаю технический результат VE-C-00, scope rev.5, SHA 9ee08862360e2eb649983019a5499c1089139715, по доказательствам Issue #12 comment 7752420478. Продолжить ранее разрешённую разработку VE-C-AUDIO-01 rev.2 и C01–C05, обязательные проверки и создание единого QA APK после D1.»
Audio owner execution request recorded in Issue #22, exact corrected Handover rev.2. No new product Decision or changed content/rights. Separate technical scope under D041/D042, exact base, approved paths and independent control registration in VERSION_C_CONTROL.md. No direct C push, no self-authorization, no relaxation of D039/D041/D044/D045. Unified QA APK after D1 only.

## Decision 047 rev.1 — оптимизация процесса разработки и интеграции Vela (16.12.2026)

**Статус: утверждено владельцем. Регистрация решения; не разрешение на изменение Android-кода, CI или защит.**

Дословная команда владельца:
> Утверждаю решение Decision 047 rev.1 — оптимизация процесса разработки и интеграции Vela в предложенном объёме. SHA базы b60a839cf35d31fd54f48e9c969a7997705f4fb2. Зарегистрировать решение без изменения Android-кода.

База development/version-c: `b60a839cf35d31fd54f48e9c969a7997705f4fb2`, проверена непосредственно до регистрации.

### Утверждённое изменение порядка работы
1. Сохранить архитектуру Android, утверждённые продуктовые требования и scope C01–C05 по D046 rev.2; не повторять согласование уже разрешённой разработки. Параллельная подготовка и тестирование, последовательная интеграция готовых пакетов с контролем текущей базы, зависимостей и отдельными контрольными точками.
2. Отменить обязательное предварительное практическое доказательство пяти независимых откатов C01–C05 из финальной C как условие единого QA APK (RB-04..08, только соответствующие положения центрального rollback audit #7669879586 и Handover Issues #13–17). Не отменять хранение отдельного diff, истории, зависимости, точных SHA и merge records. Реальный независимый revert/исправление при необходимости — отдельное согласование, проверка оставшихся функций и совместимости данных. Не требовать доказательства произвольной обратимости заранее.
3. Сохранить A/B/main/QA75, историю, резервирование и проверяемое восстановление исходников, безопасную миграцию и сохранение пользовательских данных, совместимость подписи/versionCode и предусмотренный безопасный forward rollback. Никакого удаления данных, force push, обхода защит. Сохранить независимое ревью, все обязательные продуктовые тесты, доказательства на соответствующем SHA и D1/D2/D3. Не разрешать APK до D1; AAB/Play не разрешены.
4. Разделить техническое тестирование и административный admission; последний оценивает доказательства только после их получения. Не повторять успешные технические проверки при неизменных соответствующих входах и отсутствии обоснованной технической необходимости. Не выдавать PASS за отсутствующее/неуспешное доказательство.
5. Разрешить раннее диагностическое тестирование незавершённых кандидатов без права merge, приёмки или выдачи APK; полный зарегистрированный тестовый план и независимое ревью остаются обязательными для допуска. Не расширять функциональные задания ради оптимизации.
6. При блокере классифицировать причину (продукт, тест, CI, среда, административное условие), предъявить доказательства, выбрать кратчайший безопасный путь, не повторять полный цикл автоматически. Не останавливать независимые работы ради необязательного совершенствования инфраструктуры.

D047 rev.1 заменяет только описанные требования организации интеграции и пяти предварительных откатов. Остальные положения D039/D041/D042/D043/D044/D045/D046, права, защиты, тестовые планы и полномочия сохраняются. Отдельный технический scope/авторизация необходимы для изменения исполняемых CI/скриптов/проверок; настоящее утверждение не даёт такого разрешения.

### Точная контрольная точка
PR #25 открыт, candidate `cb13f82f398a50ddef01b3e4f0d6f847c7c33743`, base совпадает с утверждённым. Full CI 49750085799 PASS, fast 49750096364 PASS, review #7763657042 completed/no findings; integrated C CI 49746955921 attempt 2 PASS. Admission 49750096359 failed ранее из-за отсутствовавшего на момент запуска ревью. Текущий кратчайший путь по действующему D046 — повтор только admission на неизменном SHA, проверка обязательных условий перед merge. Не изменять PR25 ради регистрации D047 и не аннулировать его успешные доказательства.

Запись в центральном журнале Issue #12 фиксирует утверждение сейчас. Синхронизация docs/DECISIONS.md и связанных положений в следующем согласованном docs-only control PR после завершения PR25; не создавать параллельный конкурирующий control PR и не запускать сборки исключительно для дублирования записи. До такой синхронизации и отдельного технического допуска действующие исполняемые gates не обходить. Никакого изменения Android, CI, веток, подписей или сборок в рамках этой регистрации.

### Narrow C02 rev.3 / C04 rev.2 owner authorization
Issue #12 comment 7771700881; base 07c2c5f6659464bb968a341f837c8b4dfe858d17. 

## D047 rev.1 and narrow D046 scope supplements — 16.12.2026
Owner D047 #7765047945 and C02 rev.3/C04 rev.2 authorization #7771700881 are controlling. This registration changes only five exact allowlist paths, revisions and approved base for the two packages. C02: four existing regression fixtures update expected approved HOME score/title/navigation, no removal of test IDs or unrelated assertions. C04: GameProgressStore.kt only markIntroSeen uses existing persist() instead of direct commit(), preserving stale-attempt guard, keys, data format, all other behavior. Existing failedMarkerDoesNotAdvance is mandatory red/green. Native actual timing evidence remains mandatory. D047 cancels only pre-demonstrated five independent final reverts RB-04..08, not backup/restore, data preservation, forward rollback, existing executable gates, CI or independent review. No new product change. No repeat C03 successful technical evidence solely for docs; respect exact-target executable admission. Parallel preparation/testing, serial merges. Unified QA after D1.


## Decision 048 — VE-C-RECOVERY-01 rev.1 (17.12.2026)
Owner authorization: «Разрешаю разработку и создание APK VE-C-RECOVERY-01 rev.1, Decision 048, SHA базы 9147d0a662ac00e6d6b94d7843d54d625fbcd66d. Собрать C на базе B/CI75 в отдельной ветке recovery/version-c-from-b по указанному scope. Сохранить контрольные ветки, данные, подписи, обязательные тесты и независимое ревью. APK после D1.»
New recovery base CI75; reuse approved C01–C05 and required audio changes. Preserve existing refs, mandatory tests, rights gates, independent review and data. D048 supersedes prior routing only for this recovery. Adapt the B workflow; intermediate checkpoints are report-only. No APK until D1. First checkpoint: C03 exact five source/test/marker blobs from f055be77509c74e10973103b56364395efd5c061 plus four C00 frame-test blobs from 9ee08862360e2eb649983019a5499c1089139715; native baseline red/visual audit pending. C01/C02/C04/C05/audio not yet transferred. No new product decisions.

## Decision 049 — VE-RELEASE-FIX-01 rev.2, реестр v1.1 (22.12.2026)

**Статус:** утверждено владельцем, этап 3 — разработка; проверка и приёмка впереди. База `d44200b77e2920c2a84f93a27481be7f75a4d1ae`, ветка `recovery/version-c-from-b`, CI90. Команда владельца: «Разрешаю переход к этапу 3 — реализация VE-RELEASE-FIX-01 rev.2, реестр замечаний v1.1, SHA базы d44200b77e2920c2a84f93a27481be7f75a4d1ae. Утверждаю функциональное решение M06, подписи STOP на четырёх языках и техническую спецификацию Dev Story. Сохранить неизменное QA-аудио CI90; разрешаю существующие изолированные тестовые fixtures только для обязательного CI. Не разрабатывать Regata. Выдачу нового QA APK пока не разрешаю.»

Объём: FIX-001 точные невидимые touch-зоны M01; N01–N07 M06/M07 adaptive layout, full-width control, stop/replay, current-task marker and verified wider native matrix; N08 HOME Jugar → language-neutral sound settings icon → common locked Night Pink score+Regata. STOP: ES Detener maniobra, EN Stop manoeuvre, FR Arrêter la manœuvre, RU Остановить манёвр. Только text-only dictionary row; CI90 audio pinned by exact archive, manifest and APK inventory hash. 7 missions / 43 stable tasks / 4 locale QA; commercial locales unchanged; current 43 maximum per language, display-only aggregate /172. Existing Regata guard preserved; no active module. D1, independent review and existing gates retained; no delivery artifact before separate APK permission. No AAB/Play, audio product changes, signature, data deletion, protected refs or game rule changes.

## Decision 050 rev.1 — VE-RELEASE-FIX-01 rev.2 / N09 (24.12.2026)

**Статус:** утверждено владельцем, разработка и QA APK разрешены условно после D1 и независимого ревью точного кандидата. База: `a809e66e50265060e85607218a3daee95addaf4c` (CI96), `recovery/version-c-from-b`. Команда владельца: «Утверждаю Decision 050 rev.1 — приоритет утверждённой геометрии и единая адаптация текста внутри неё. Разрешаю разработку и создание QA APK VE-RELEASE-FIX-01 rev.2 / N09 на базе a809e66e50265060e85607218a3daee95addaf4c. Не изменять утверждённую геометрию, аудио и игровую механику. Regata не разрабатывать. Завершить D1 и независимое ревью перед передачей APK.» [Registration](https://github.com/VasilenkoElinaAdler/Vela/pull/31#issuecomment-8039585576).

Приоритет: утверждённая геометрия кнопок и композиции. Не менять их размеры/пропорции для экстремального увеличения шрифта, не складывать равнозначные кнопки вертикально и не менять текст/терминологию. Сохранять измерение реального текста, целые слова, единый размер равнозначной группы, действующие минимумы, полное локализованное accessibility-имя. Реализация: единая локальная верхняя граница эффективного fontScale = 1.3 (доказанная CI96 геометрия); до 1.3 системная настройка применяется без изменения, выше 1.3 приложение использует проверенный envelope и существующее измерение текста. Не изменять глобальные настройки Android, density dp или язык. Полное визуальное масштабирование до 200% не обещается; компромисс доступности в пользу утверждённой геометрии. D050 заменяет только требование D049 об изменении композиции при экстремальном fontScale и запрет выдачи QA APK для данного кандидата после D1/ревью. Остальные Decision действуют.

Исследование: Issue #33, фактическое обрезание RU «Звуковые эффекты» при 2.0. Изолированная проверка [51625491524](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/51625491524) на `d38ef75a096b7d0fa2bc06c14d1dd1de450f37ba`: обе native API35 матрицы 320×640 и 430×932 при реальном fontScale 2.0 PASS; 104 PNG/JSON, 56 mission-language-profile combinations, четыре языка, HOME/каталог/настройки/M01–M07/STOP/replay. Сохранены 10 исходных профилей 1.0/1.3; две дополнительные матрицы 2.0 на том же APK, сравнение 32 наборов размеров controls с соответствующими 1.3, без снятия прежних assertions. Изолированная проверка не заменяет D1 точного кандидата. Аудиоинвентарь CI90 неизменен: `4cc8e6348caaedf39c45094f4173b3e6e18b688785fcf1b409fe35313869ff0b`. Без изменения механики, миссий, ID, данных, аудио, подписей, protected refs, Regata. QA-only выдача после D1 и независимого ревью того же SHA; B01 сохраняется (при несовместимой подписи только отдельное чистое устройство/профиль, не удалять установленную версию/данные). D2/D3/AAB/Play не разрешены.
