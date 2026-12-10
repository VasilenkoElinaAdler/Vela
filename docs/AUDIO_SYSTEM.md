# Audio architecture — Decision 025 / VE-AUDIO (2026-12-01)

Status: authorized points 35–44, candidate implementation, validation pending. Same stabilization branch and target version 0.3.6. No paid services, new recordings, provider SDK, network permission, mechanics, artwork or signing changes.

## Source and runtime

- `app/src/main/audio_library/audio_manifest.json` is the authoritative audio selection. All 14 original unique OGG payloads are now physically separated in voice/es, feedback and rewards folders, extracted losslessly from the original archives. The legacy race wrong event references the same original wrong file. Source entries use an independent OGG file path and SHA-256 (legacy ZIP-entry descriptors also remain supported for migration). Keep unselected candidate files in this source directory, outside Android runtime assets.
- Six supported categories: voice, characters, interface, feedback, rewards, ambience. Only selected events play. The existing correct/wrong/complete sounds retain exact original bytes; streak maps to correct and error reaction to wrong. Future events remain null. No click sound, ambience, speech autoplay or additional reward has been enabled.
- Language map supports four complete language sets, only es active. Other language identities not assumed. No speech in another language unless content and a full set are approved and enabled. Current mission passes its actual displayed Spanish language explicitly. Missing voice/effect plays silence; image/mission/game state is independent.
- Python 3 (already used in CI) stages generated Android assets on Gradle preBuild. Original archives unchanged in Git; generated art-only ZIPs contain byte-identical WebP entries. Unique selected audio payloads are deduplicated by SHA-256 under audio/clips; obsolete first prototype ZIP is retained in source but no longer packaged. Build tests verify artwork, selected bytes, checksums and no unused recordings. No runtime library dependencies.
- Single AudioController uses MediaPlayer, one clip at once. Priority completion > accepted answer feedback > explicit speech; equal priority replaces. One feedback event per accepted answer; no queue. Leave mission, route change, pause/stop, disable active channel => stop/release. Missing/failed clip does not prevent gameplay. Per-clip volume 0..1 in manifest. No continuous background sound.
- Existing home gains Ajustes de sonido button after progress. Dialog switches Voz and Efectos de sonido, both initially enabled, saved independently in local vela_audio prefs. Neither controls achievements, hearts, mission state or progression. User authorized both switches in point 41; exact placement/dialog text is implementation choice, uses same existing theme.

## Replace one sound

1. Place an OGG under app/src/main/audio_library (for example characters/seagull_01.ogg). Keep original art and game logic unchanged.
2. Add clip record: unique ID, category, source file path + SHA-256, volume, license identifier/status/source/notes and documentary evidence if verified.
3. Change only the target event mapping (e.g. seagull.ups); ordinary wrong answers keep their existing separate mapping. For terms change only voice language + term ID. Existing old files remain source history; only selected clips are packed.
4. Run python3 scripts/prepare_audio_assets.py, tests, and CI. New APK required; no dynamic network downloads, no runtime code changes needed for replacing mapped files.
5. Owner listens to candidates separately before approving actual replacements.

## License and size gate

All previous sounds have incomplete provenance documentation; no invented license. The 15 logical clip IDs map to 14 unique OGG files totalling 94,816 bytes (11 words, 3 effects; legacy race wrong equals mission wrong). SHA-256 values were independently extracted from build #11 archives whose Git blob hashes match the repository. Preview may preserve them; production is blocked by `verifyLicensedAudio` (Gradle release) and `--require-licensed` until documented rights. A verified status is an evidence record, not automatic legal proof. OGG framing, max 1 MB per clip and proposed engineering budget 4 MB for selected audio checked. Budget is a guardrail, not an approved change to overall APK size goal. Free sources may be evaluated later, no account/purchase/plugin needed.

## Acceptance extension

| ID | Criterion | Evidence expected |
|---|---|---|
| AUD01 | Separate source/runtime audio and images; preserve exact selected originals | Python test_audio_assets + verify_audio_apk; source blob diff |
| AUD02 | 11 es IDs correctly mapped, incomplete active language rejected, no other locale enabled | Manifest validator + MissionAssetTest decoding |
| AUD03 | Each accepted event resolves once, distinct reaction keys with same original effects | AudioPolicyTest + game regression |
| AUD04 | Independent persistent switches and priority; both can be off | AudioPolicyTest + AudioSettingsTest |
| AUD05 | Offline; missing sound does not alter gameplay; stop on leave/background | Controller checks + offline emulator + physical listening pending |
| AUD06 | Replacement via manifest only; unused candidates not packaged | Python replacement isolation and APK verification |
| AUD07 | License status, source/hash, size/formats verified; no unknown rights in release | Python negative cases, verifyLicensedAudio |
| AUD08 | Original recordings still audible and naturalness not claimed | Actual Android decode; real-device/owner listening remains pending |

No acceptance status upgraded before actual results. Candidate #13 failed on Android-test DpRect width/height compile; corrected in 5300a0184764a67c0095a4fb9d7ee41933c21d95 (only test bounds, no runtime behavior). Current CI reruns all stabilization tests. Existing 38-scenario matrix remains in force; these eight audio criteria extend it without replacing it. B01 signing compatibility unchanged; main remains 0.3.5. No APK until approved gates.

## Decision 030 — common speech control (10.12.2026)

The mission-wide central speaker replaces separate Escuchar buttons, not AudioController or Ajustes de sonido. See canonical UI-04 in PROJECT_CONTRACT.md and HDR04–HDR06 in ACCEPTANCE_MATRIX.csv. Only approved local task-specific speech is played; disabled/missing voice keeps the same visible slot without claiming playback. Preserve Decision 025 settings, priority, lifecycle cancellation, rights and offline requirements. M07's approved tutorial sequence and correct-term repetition apply only when M07 is separately integrated; do not change current catalogue or feedback policy.
