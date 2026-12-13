# Rush or Risk for Android — engineering branch

This is the first native Kotlin Android pass based on the iOS game in this repository. Open `android/` in Android Studio. Build with `./gradlew :app:assembleDebug :app:testDebugUnitTest` using JDK 17 and Android SDK 36. The application ID is a proposed development identifier, `com.otisexecutionsystems.rushorrisk`; the owner must approve it before Play Console creation. The debug APK is not a release artifact.

The planned Google Play offer is a $3.99 one-time paid download with no advertisements, subscriptions, or in-app purchases. No store listing, financial setup, or production Play Games record is created here.

## Parity reference

- `LevelDefinition.swift`, `SpawnDirector.swift`, `GameDifficulty.swift`, `ScoreManager.swift`, `GameSession.swift`, `HazardSystem.swift`, `ChallengeDirector.swift`, `GameScene.swift`, and `ArcadeGameCenter.swift` in the iOS project.
- All 20 stage definitions are checked against `ios-levels-v1.csv`. Stages 1 and 2 use the iPhone's 10 and 14 catch targets and original speeds. `ios-replay-v1.csv` checks scoring, Shield, Slow Motion, and Endless rules.
- Records appear at the pattern's normalized X position near the upper arena horizon after the same 0.34-second warning as iPhone. They fall vertically with the iPhone's small wobble, rotation, and conditional wind drift; no player tracking exists. The character's horizontal position does not set record X.
- `DroppinBombs.swift` is an inactive iPhone compatibility shim. Neither active iPhone `GameScene.swift` nor Android gameplay spawns bombs. The Bomb PNG remains untouched in source assets; Android does not load it for gameplay.
- The bird uses the original 104×70-point body and 70×46/72×48-point wing layout, scaled by Android density and the iPhone's arena rule. Touch drag now moves relative to the initial catcher position; a tap moves toward its target at the iPhone speed.
- Catches score `10 × min(5, 1 + streak / 8)` after the streak increments. A miss breaks the streak and costs one life unless shield is active. Shield arrives every tenth catch if absent; every fifteenth catch starts five seconds of 0.62x gameplay speed. Perfect stage completion adds 50% of that stage's bonus.
- Endless unlocks after stage 20. Local progress and best scores use Android private preferences. Campaign total counts sequential completed stages only.
- The game copies the iOS repository's original PNG and WAV files into `app/src/main/assets`; Android uses the home art, backdrop, character, record, catcher, bird, and both music loops. AvenirNext is an Apple system font in the iOS code, not a bundled font; Android currently uses its system sans serif. The repository has no standalone license or asset attribution file, so owner confirmation of artwork/music rights for Google Play is outstanding.

## Play Games handoff

`PlayGamesPlan.kt` defines the three logical destinations (campaign total, Endless best, Endless weekly) and seven achievement events. A deferred gateway receives events during development; it makes no network calls. Before enabling Google Play Games Services, the owner must create/authorize the Play app and game project, confirm the Android application ID, supply Android OAuth and resource IDs, and test authentication and submissions in a nonproduction track. Google native weekly leaderboard timeframes reset Sunday 07:00 UTC; the Apple candidate uses Monday 05:00 UTC. Treat them as platform specific competitions.

## Physical qualification

The approved Motorola moto g play (2023), Android 13/API 33, ran the API 36 target debug APK. `PHYSICAL_QUALIFICATION.md` records the earlier baseline; `IOS_PARITY_AUDIT.md` records the source-based corrections and new physical evidence. Debug qualification runs are visibly marked and do not write campaign progress.

## Remaining engineering qualification

- Connect the deferred Play Games gateway to the v2 SDK after owner-controlled resource creation, including sign-in, local outbox/retry, and authenticated leaderboard/achievement UI.
- Compare full game feel and hazard timing on a physical Android tablet and against the accepted iOS build. Bird carry, wind, earthquake, bounce motion, and audio transitions need side by side owner acceptance.
- Test the new Canvas virtual controls with TalkBack and switch access on a physical device. Touch, keyboard D-pad, and controller start/pause exist now.
- Confirm art and audio licensing, perform physical audio and interruption checks, and collect production store screenshots.
- Plan the signed AAB, Play App Signing, Data safety, content rating, financial profile and paid pricing only after engineering acceptance. No Play app or production record is created by this branch.

Debug builds accept `--ei qualificationStage N` (and optional `--ez qualificationEndless true`) when launching `GameActivity`. This exercises a specified stage on-device with a visible **DEBUG QUALIFICATION** mark, extra lives, muted qualification music, and no progress writes. It is ignored in release builds.
