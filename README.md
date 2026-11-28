# Vela Elina Cards

Native Android educational sailing game, Kotlin + Jetpack Compose, one Bubble Gum style, offline. Current verified test build: 0.3.5-parts-preview-debug (versionCode 8), [GitHub Actions build #11](https://github.com/VasilenkoElinaAdler/Vela/actions/runs/46161276018). Spanish only; 30 draft cards preserved. Two active boat-parts missions (7 + 6 tasks); Regata disabled. No ads, accounts, telemetry, purchases or required downloads.

## Mandatory development system — 1.0 (Decision 023)

Every developer, including AI, must read these documents before proposing or implementing a task:

- [AGENTS.md](AGENTS.md) — entry instructions and change authorization.
- [DEVELOPMENT_PROTOCOL.md](DEVELOPMENT_PROTOCOL.md) — mandatory workflow, Definition of Ready, Definition of Done and release gates.
- [PROJECT_CONTRACT.md](docs/PROJECT_CONTRACT.md) — approved requirements (A), proposals (P), deferred decisions (D).
- [ACCEPTANCE_MATRIX.csv](docs/ACCEPTANCE_MATRIX.csv) — 38 independent acceptance scenarios; baseline results, not evidence that new tests have run.
- [AUDIT_0.3.5.md](docs/AUDIT_0.3.5.md) — 26 audit findings, evidence and priorities.
- [STATUS](docs/STATUS.md) and [DECISIONS](docs/DECISIONS.md) — current state and owner approvals.
- [QA_GATE](docs/QA_GATE.md), [TEST_PLAN](docs/TEST_PLAN.md), [RELEASE](docs/RELEASE.md), [CHANGELOG](docs/CHANGELOG.md).

## Supporting and historical documentation

[Master plan](docs/MASTER_PLAN.md), [requirements](docs/REQUIREMENTS.md), [game system](docs/GAME_SYSTEM.md), [design](docs/DESIGN.md), [parts curriculum](docs/PARTS_CURRICULUM.md), [parts preview](docs/PARTS_PREVIEW.md), [regata layers](docs/REGATA_LAYERS.md), [regata preview](docs/REGATA_PREVIEW.md), [rewards](docs/REWARDS.md). Historical values are not current rules; explicit later decisions supersede only the affected scope.

## Current development gate

No new missions until the navigation foundation is designed, explicitly approved, implemented and verified. Decision 023 authorizes documentation only. Navigation proposals, CI protections, signing changes, code, UI, new content and publication all require separate approval. Version 0.3.5 is a known-defect baseline, not a new DoD-compliant release.

## Build (existing workflow, not changed by Decision 023)

Java 17, Gradle 8.11.1, Android SDK 36. Existing [GitHub Actions workflow](.github/workflows/android.yml) validates cards and both parts catalogues/assets, runs unit tests, compiles debug APK and instrumentation tests, reports APK size and runs Android emulator checks before uploading. Successful old CI does not establish compliance with all new acceptance criteria. Download only a verified artifact; compare APK and ZIP sizes separately. Do not commit secrets or personal data to this public repository.
