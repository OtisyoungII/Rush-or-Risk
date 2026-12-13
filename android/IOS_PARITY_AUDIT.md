# iPhone source parity correction — 2026-12-12

Reference: the checked-in iPhone `GameScene.swift`, `LevelDefinition.swift`, `SpawnDirector.swift`, `GameplayLayout.swift`, `HazardSystem.swift`, `ChallengeDirector.swift`, `GameSession.swift`, and `AudioManager.swift`. The Apple source and release branch were not modified. No iPhone device or accepted iPhone capture was available on this Windows machine, so source equivalence below is not a claim of final visual or feel parity.

| Area | iPhone source | Corrected Android | Remaining check |
| --- | --- | --- | --- |
| Bombs | `DroppinBombs.swift` is an inactive compatibility shim; active `GameScene` never creates a Bomb node. | No live Bomb node, tracking, or homing. The old character-to-target travel of record sprites was removed. | Confirm that the owner's accepted iPhone build matches the checked-in source. |
| Records | `SpawnDirector` selects normalized X. `GameScene` warns for 0.34 s plus instruction delay, spawns at `boss.frame.minY - 22` points, and falls at the level's speed. X changes only through small wobble, wind, or bird interaction. | Same pattern X, warning delay, upper-horizon Y formula, downward speed, wobble, wind, rotation, and source-sized record. A yellow/pink 0.3 s telegraph marks the pattern X. No active-record cap is imposed by either active scene. | Compare an actual iPhone recording frame by frame. |
| Bird | Original body 104×70 points, layered wings 70×46 and 72×48 points, scaled by `clamp(min(arena width, height)/320, 0.9, 1.25)` in scene points; wings flap and entry side flips the whole sprite. | Original byte-identical art, point-to-density scale, layered and animated wings, mirrored entry direction. Existing carry, redirect, release position, and 0.65 s slowed release retained. | Physical tablet and iPhone silhouette comparison. |
| Character/catcher | Character is a square `0.19 × min(arena width, height)` near the upper arena edge. Catcher is `min(154 points, 23% arena width)` wide and `max(24 points, 8% unit)` tall; drag is relative and tap targets at 2.6 arena widths/second. | Matching size and placement formulas; relative drag and targeted tap. | iPhone character reaction animation is richer than Android's current static character rendering. |
| Rules/hazards | Stages 1–2 require 10 and 14 catches at 1.15/1.10 s intervals and 205/229 point-per-second record speeds. Shield, Slow Motion, wind, bird, quake, scoring, and Endless rules are source-defined. | Restored all 20 iPhone level definitions and source replay fixtures; deterministic hazard rules and score/power-up tests pass. | Human side-by-side difficulty and responsiveness check, especially dense late stages. |
| Audio/lifecycle | Two original WAV loops, audio off by default, iPhone music fades on context changes and handles interruptions. | Same WAV bytes, off by default, playback/pause/resume verified by physical instrumentation; foreground/background pause observed. | Audible check and fade/route-change comparison remain. |

## Normalized trajectory check

- Active Bomb trajectories on each platform: **none** in the checked-in gameplay implementation. The Bomb PNG is a retained source asset, not an active hazard.
- Stage 2's first record starts at normalized horizontal `x = 0.22` on both platforms, regardless of character or catcher X. Its normalized vertical origin is `y = 1 - (1.12 × character height + 22 points) / arena height`, measured upward from the arena floor. Android converts the 22-point offset by display density.
- Without wind or bird contact, after `t` seconds the center follows `y(t) = y(0) - 229 points/second × t / arena height in points`; on Android the equivalent is `229 × display density × t / arena height in pixels`. Character speed uses the same point-to-pixel conversion. X has only the iPhone's `sin(phase) × 0.008 × dt` normalized wobble. Android unit tests assert this trajectory and that moving the catcher does not steer the record.
- On the Motorola, the stage 2 screenshot shows the first record at the left pattern position while the character is right of center. This is actual physical-device evidence; no physical iPhone coordinates were measured.

## Physical evidence

- Approved Motorola moto g play (2023), Android 13/API 33, physical ADB serial `ZY22JMDHLS`; no Android tablet was connected, and no tablet emulator was configured.
- Final debug APK: `rush-or-risk-api36-ios-parity-debug.apk`, package `com.otisexecutionsystems.rushorrisk`, target API 36, SHA-256 `4A8AA9880F9D26DB79342BDC7FF80468ED962AC848815496E7861E478BB8ADD8` (5,797,339 bytes). In-place install succeeded. Private preference SHA-256 before and after remained `32890E324DAFB983C750484CD76AAC26E790C2B1345EEC168F6E342043B2E682`.
- 12 JVM unit tests and 4 physical Android instrumentation tests passed. Instrumentation covers all 20 rule completions, opening record catch, hazards/pause, and decoding/start/pause/resume of both WAV loops at zero player volume.
- Actual captures are in task workspace `outputs/android/physical-moto-g-play-2023/`: before `before-parity-stage4.mp4`, `before-parity-stage4.png`, `before-parity-bird.png`; after `after-parity-stage4.mp4` (same stage as before), `after-parity-stage4.png`, `after-parity-final-records.mp4`, `after-parity-final-records.png`, `after-parity-final-bird.mp4`, `after-parity-final-bird-pass-1.png`. The final after recordings and screenshots were captured from the APK with the SHA-256 above. All qualification play is marked, uses extra lives, and does not write campaign progress.
- On the Motorola, pause survived Home/background/foreground; a tap on Resume continued the same stage and scored another catch. The saved preference hash remained unchanged.

## Acceptance gaps

The owner still needs to compare this APK with the accepted iPhone game in hand, including the late-stage density, bomb/record interpretation, bird silhouette and carry interaction, actual audio, character reactions, and control feel. A physical Android tablet, accessible input review, and Play Games test resources are also outstanding. No Google Play production services or submission were touched.
