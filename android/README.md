# Rush or Risk for Android — engineering branch

This is the first native Kotlin Android pass based on the iOS game in this repository. Open `android/` in Android Studio. Build with `./gradlew :app:assembleDebug :app:testDebugUnitTest` using JDK 17 and Android SDK 36. The application ID is a proposed development identifier, `com.otisexecutionsystems.rushorrisk`; the owner must approve it before Play Console creation. The debug APK is not a release artifact.

The planned Google Play offer is a $3.99 one-time paid download with no advertisements, subscriptions, or in-app purchases. No store listing, financial setup, or production Play Games record is created here.

## Parity reference

- `LevelDefinition.swift`, `SpawnDirector.swift`, `GameDifficulty.swift`, `ScoreManager.swift`, `GameSession.swift`, `HazardSystem.swift`, `ChallengeDirector.swift`, `GameScene.swift`, and `ArcadeGameCenter.swift` in the iOS project.
- All 20 stage targets, themes, pattern orders, spawn intervals, speeds, concurrent record limits, and completion bonuses are transcribed into `GameCore.kt` and checked with Kotlin tests.
- `ios-replay-v1.csv` is a platform neutral replay fixture for scoring, shield, slow motion, and completion. The Android unit test executes it; it can be consumed by a later Swift parity test without changing the Apple release branch.
- Catches score `10 × min(5, 1 + streak / 8)` after the streak increments. A miss breaks the streak and costs one life unless shield is active. Shield arrives every tenth catch if absent; every fifteenth catch starts five seconds of 0.62x gameplay speed. Perfect stage completion adds 50% of that stage's bonus.
- Endless unlocks after stage 20. Local progress and best scores use Android private preferences. Campaign total counts sequential completed stages only.
- The game copies the iOS repository's original PNG and WAV files into `app/src/main/assets`; Android uses the home art, backdrop, character, record, catcher, bird, and both music loops. AvenirNext is an Apple system font in the iOS code, not a bundled font; Android currently uses its system sans serif. The repository has no standalone license or asset attribution file, so owner confirmation of artwork/music rights for Google Play is outstanding.

## Play Games handoff

`PlayGamesPlan.kt` defines the three logical destinations (campaign total, Endless best, Endless weekly) and seven achievement events. A deferred gateway receives events during development; it makes no network calls. Before enabling Google Play Games Services, the owner must create/authorize the Play app and game project, confirm the Android application ID, supply Android OAuth and resource IDs, and test authentication and submissions in a nonproduction track. Google native weekly leaderboard timeframes reset Sunday 07:00 UTC; the Apple candidate uses Monday 05:00 UTC. Treat them as platform specific competitions.

## Remaining engineering qualification

- Connect the deferred Play Games gateway to the v2 SDK after owner-controlled resource creation, including sign-in, local outbox/retry, and authenticated leaderboard/achievement UI.
- Compare full game feel and hazard timing on a physical Android phone and tablet with the accepted iOS build. Bird carry, wind, earthquake, bounce motion, and audio transitions need side by side tuning.
- Add accessible virtual controls and screen reader semantics for the custom Canvas menus; touch, keyboard D-pad, and controller start/pause exist now.
- Confirm art and audio licensing, perform physical audio and interruption checks, and collect production store screenshots.
- Plan the signed AAB, Play App Signing, Data safety, content rating, financial profile and paid pricing only after engineering acceptance. No Play app or production record is created by this branch.
